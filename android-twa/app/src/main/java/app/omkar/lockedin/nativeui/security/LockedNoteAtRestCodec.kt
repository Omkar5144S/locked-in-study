package app.omkar.lockedin.nativeui.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONObject
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.spec.SecretKeySpec

/**
 * v3.6.13 G2: At-rest encryption wrapper for locked notebook artifacts.
 *
 * Locked deck JSON (recognized text, transcripts, audio paths, PDF text, page content) is
 * sealed into an AES-256-GCM envelope before being written to disk; the per-install key is
 * kept in EncryptedSharedPreferences (Android Keystore backed) with a guarded fallback for
 * environments where Keystore is unavailable. List/metadata operations never see plaintext.
 */
object LockedNoteAtRestCodec {
    private const val PREFS_NAME = "lockedin_note_lock_at_rest_v1"
    private const val KEY_AT_REST = "at_rest_key_b64"
    private const val MARKER = "\"lockedNoteAtRest\":true"
    private val keyCache = ConcurrentHashMap<String, SecretKeySpec>()
    private val random = SecureRandom()

    private fun prefs(context: Context): SharedPreferences {
        val appCtx = context.applicationContext
        return runCatching {
            val masterKey = MasterKey.Builder(appCtx)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appCtx,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            appCtx.getSharedPreferences("${PREFS_NAME}_fallback", Context.MODE_PRIVATE)
        }
    }

    internal fun getOrCreateKey(context: Context): SecretKeySpec {
        val cacheKey = context.applicationContext.packageName
        keyCache[cacheKey]?.let { return it }
        synchronized(this) {
            keyCache[cacheKey]?.let { return it }
            val prefs = prefs(context)
            val stored = prefs.getString(KEY_AT_REST, null)
            val bytes = stored?.let { runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull() }
                ?.takeIf { it.size == 32 }
                ?: ByteArray(32).also { random.nextBytes(it) }.also {
                    prefs.edit().putString(KEY_AT_REST, Base64.encodeToString(it, Base64.NO_WRAP)).apply()
                }
            val key = SecretKeySpec(bytes, "AES")
            keyCache[cacheKey] = key
            return key
        }
    }

    internal fun resetForTest() {
        keyCache.clear()
    }

    fun isLockedEnvelope(raw: String): Boolean =
        raw.trimStart().startsWith("{") && raw.contains(MARKER)

    /** Wraps [plaintextJson] with AES-256-GCM; returns a JSON envelope safe to persist. */
    fun seal(context: Context, deckId: String, plaintextJson: String): String {
        val key = getOrCreateKey(context)
        val salt = NoteLockCrypto.generateSalt()
        val envelope = NoteLockCrypto.encryptText(
            text = plaintextJson,
            key = key,
            salt = salt,
            iterations = NoteLockCrypto.DEFAULT_PBKDF2_ITERATIONS,
            aad = "locked-note-at-rest:$deckId"
        )
        return JSONObject()
            .put("lockedNoteAtRest", true)
            .put("v", 1)
            .put("deckId", deckId)
            .put("envelope", envelope.toJson())
            .toString()
    }

    /** Returns decrypted JSON if [raw] is an envelope; otherwise returns [raw] unchanged. */
    fun open(context: Context, raw: String): String {
        if (!isLockedEnvelope(raw)) return raw
        return runCatching {
            val obj = JSONObject(raw)
            val deckId = obj.optString("deckId", "")
            val envelope = EncryptedEnvelope.fromJson(obj.optJSONObject("envelope"))
                ?: return raw
            val key = getOrCreateKey(context)
            NoteLockCrypto.decryptText(
                envelope = envelope,
                key = key,
                aad = "locked-note-at-rest:$deckId"
            )
        }.getOrDefault(raw)
    }
}
