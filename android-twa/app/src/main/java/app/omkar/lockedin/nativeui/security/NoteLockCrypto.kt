package app.omkar.lockedin.nativeui.security

import androidx.annotation.Keep
import org.json.JSONObject
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * v3.6.5 G1: Configurable auto-lock timeout for unlocked notes.
 */
@Keep
enum class AutoLockTimeout(val id: String, val label: String, val durationMs: Long) {
    ONE_MIN("1m", "1 min", 60_000L),
    FIVE_MIN("5m", "5 min", 300_000L),
    FIFTEEN_MIN("15m", "15 min", 900_000L),
    NEVER("never", "Never", -1L);

    companion object {
        fun fromId(id: String?): AutoLockTimeout =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: FIVE_MIN
    }
}

/**
 * v3.6.5 G1: Authenticated AES-256-GCM envelope.
 * Never stores the passphrase; uses unique 12-byte random nonce per encryption and
 * PBKDF2-HMAC-SHA-256 with >= 600,000 iterations (OWASP baseline).
 */
@Keep
data class EncryptedEnvelope(
    val version: Int = FORMAT_VERSION,
    val kdf: String = KDF_PBKDF2_SHA256,
    val iterations: Int = NoteLockCrypto.DEFAULT_PBKDF2_ITERATIONS,
    val saltB64: String,
    val ivB64: String,
    val ciphertextB64: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("version", version)
        put("kdf", kdf)
        put("iterations", iterations)
        put("saltB64", saltB64)
        put("ivB64", ivB64)
        put("ciphertextB64", ciphertextB64)
    }

    companion object {
        const val FORMAT_VERSION = 1
        const val KDF_PBKDF2_SHA256 = "PBKDF2WithHmacSHA256"

        fun fromJson(obj: JSONObject?): EncryptedEnvelope? {
            if (obj == null) return null
            val salt = obj.optString("saltB64", "")
            val iv = obj.optString("ivB64", "")
            val ct = obj.optString("ciphertextB64", "")
            if (salt.isBlank() || iv.isBlank() || ct.isBlank()) return null
            return EncryptedEnvelope(
                version = obj.optInt("version", FORMAT_VERSION),
                kdf = obj.optString("kdf", KDF_PBKDF2_SHA256),
                iterations = obj.optInt("iterations", NoteLockCrypto.DEFAULT_PBKDF2_ITERATIONS),
                saltB64 = salt,
                ivB64 = iv,
                ciphertextB64 = ct
            )
        }
    }
}

/**
 * v3.6.5 G1: Encrypted snapshot of all sensitive artifacts of a locked note.
 * Each artifact is encrypted with its own unique 12-byte AES-GCM nonce under the derived key.
 */
@Keep
data class EncryptedNoteBundle(
    val body: EncryptedEnvelope,
    val snippet: EncryptedEnvelope,
    val transcript: EncryptedEnvelope,
    val thumbnail: EncryptedEnvelope?,
    val audio: EncryptedEnvelope?
)

@Keep
data class DecryptedNoteBundle(
    val body: String,
    val snippet: String,
    val transcript: String,
    val thumbnailBytes: ByteArray?,
    val audioBytes: ByteArray?
)

/**
 * v3.6.5 G1: Hardened per-note passphrase encryption engine (SN-03 fix).
 * - Uses PBKDF2-HMAC-SHA-256 (>= 600,000 iterations by default) + AES-256-GCM (128-bit tag).
 * - Never stores passphrase in plaintext.
 * - Optional Keystore wrapper wraps the derived key (never replaces it).
 */
@Keep
object NoteLockCrypto {
    const val DEFAULT_PBKDF2_ITERATIONS: Int = 600_000
    const val MIN_SECURE_ITERATIONS: Int = 600_000
    const val SALT_BYTES: Int = 16
    const val GCM_IV_BYTES: Int = 12
    const val GCM_TAG_BITS: Int = 128
    const val KEY_BITS: Int = 256
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"

    private val secureRandom = SecureRandom()
    private val b64Encoder = Base64.getEncoder()
    private val b64Decoder = Base64.getDecoder()

    fun generateSalt(bytes: Int = SALT_BYTES): ByteArray =
        ByteArray(bytes.coerceAtLeast(16)).also(secureRandom::nextBytes)

    fun generateNonce(): ByteArray =
        ByteArray(GCM_IV_BYTES).also(secureRandom::nextBytes)

    fun deriveKey(
        passphrase: CharArray,
        salt: ByteArray,
        iterations: Int = DEFAULT_PBKDF2_ITERATIONS
    ): SecretKeySpec {
        require(passphrase.isNotEmpty()) { "Passphrase must not be empty" }
        require(salt.size >= 16) { "Salt must be at least 16 bytes" }
        require(iterations >= MIN_SECURE_ITERATIONS) {
            "PBKDF2 iterations must be >= $MIN_SECURE_ITERATIONS (got $iterations)"
        }
        val spec = PBEKeySpec(passphrase, salt, iterations, KEY_BITS)
        val raw = SecretKeyFactory.getInstance(EncryptedEnvelope.KDF_PBKDF2_SHA256)
            .generateSecret(spec)
            .encoded
        spec.clearPassword()
        return SecretKeySpec(raw, "AES")
    }

    /** Zeroes sensitive character arrays in place after key derivation. */
    fun wipeChars(chars: CharArray) {
        chars.fill('\u0000')
    }

    fun encryptBytes(
        plaintext: ByteArray,
        key: SecretKeySpec,
        salt: ByteArray,
        iterations: Int = DEFAULT_PBKDF2_ITERATIONS,
        aad: ByteArray? = null
    ): EncryptedEnvelope {
        val iv = generateNonce()
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad != null && aad.isNotEmpty()) cipher.updateAAD(aad)
        val ct = cipher.doFinal(plaintext)
        return EncryptedEnvelope(
            version = EncryptedEnvelope.FORMAT_VERSION,
            kdf = EncryptedEnvelope.KDF_PBKDF2_SHA256,
            iterations = iterations,
            saltB64 = b64Encoder.encodeToString(salt),
            ivB64 = b64Encoder.encodeToString(iv),
            ciphertextB64 = b64Encoder.encodeToString(ct)
        )
    }

    fun decryptBytes(
        envelope: EncryptedEnvelope,
        key: SecretKeySpec,
        aad: ByteArray? = null
    ): ByteArray {
        val iv = b64Decoder.decode(envelope.ivB64)
        val ct = b64Decoder.decode(envelope.ciphertextB64)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad != null && aad.isNotEmpty()) cipher.updateAAD(aad)
        return cipher.doFinal(ct)
    }

    fun encryptText(
        text: String,
        key: SecretKeySpec,
        salt: ByteArray,
        iterations: Int = DEFAULT_PBKDF2_ITERATIONS,
        aad: String? = null
    ): EncryptedEnvelope = encryptBytes(
        plaintext = text.toByteArray(Charsets.UTF_8),
        key = key,
        salt = salt,
        iterations = iterations,
        aad = aad?.toByteArray(Charsets.UTF_8)
    )

    fun decryptText(
        envelope: EncryptedEnvelope,
        key: SecretKeySpec,
        aad: String? = null
    ): String = String(
        decryptBytes(envelope, key, aad?.toByteArray(Charsets.UTF_8)),
        Charsets.UTF_8
    )

    /** Encrypts body, snippet, transcript, thumbnail, and audio with distinct nonces. */
    fun encryptNoteBundle(
        noteId: String,
        body: String,
        snippet: String,
        transcript: String,
        thumbnailBytes: ByteArray?,
        audioBytes: ByteArray?,
        key: SecretKeySpec,
        salt: ByteArray,
        iterations: Int = DEFAULT_PBKDF2_ITERATIONS
    ): EncryptedNoteBundle = EncryptedNoteBundle(
        body = encryptText(body, key, salt, iterations, aad = "$noteId:body"),
        snippet = encryptText(snippet, key, salt, iterations, aad = "$noteId:snippet"),
        transcript = encryptText(transcript, key, salt, iterations, aad = "$noteId:transcript"),
        thumbnail = thumbnailBytes?.let { encryptBytes(it, key, salt, iterations, aad = "$noteId:thumb".toByteArray()) },
        audio = audioBytes?.let { encryptBytes(it, key, salt, iterations, aad = "$noteId:audio".toByteArray()) }
    )

    fun decryptNoteBundle(
        noteId: String,
        bundle: EncryptedNoteBundle,
        key: SecretKeySpec
    ): DecryptedNoteBundle = DecryptedNoteBundle(
        body = decryptText(bundle.body, key, aad = "$noteId:body"),
        snippet = decryptText(bundle.snippet, key, aad = "$noteId:snippet"),
        transcript = decryptText(bundle.transcript, key, aad = "$noteId:transcript"),
        thumbnailBytes = bundle.thumbnail?.let { decryptBytes(it, key, aad = "$noteId:thumb".toByteArray()) },
        audioBytes = bundle.audio?.let { decryptBytes(it, key, aad = "$noteId:audio".toByteArray()) }
    )

    /** Wraps the passphrase-derived AES key under a Keystore/biometric wrapping key (never replaces it). */
    fun wrapDerivedKey(derivedKey: SecretKeySpec, wrappingKey: SecretKey): EncryptedEnvelope {
        val dummySalt = generateSalt()
        val wrapSpec = SecretKeySpec(wrappingKey.encoded, "AES")
        return encryptBytes(
            plaintext = derivedKey.encoded,
            key = wrapSpec,
            salt = dummySalt,
            iterations = DEFAULT_PBKDF2_ITERATIONS,
            aad = "keystore-wrap".toByteArray(Charsets.UTF_8)
        )
    }

    fun unwrapDerivedKey(wrapped: EncryptedEnvelope, wrappingKey: SecretKey): SecretKeySpec {
        val wrapSpec = SecretKeySpec(wrappingKey.encoded, "AES")
        val raw = decryptBytes(
            envelope = wrapped,
            key = wrapSpec,
            aad = "keystore-wrap".toByteArray(Charsets.UTF_8)
        )
        return SecretKeySpec(raw, "AES")
    }

    /** Generates an ephemeral AES-256 key suitable for JVM testing of key-wrapping flows. */
    fun generateWrappingKeyForTest(): SecretKey =
        KeyGenerator.getInstance("AES").apply { init(KEY_BITS, secureRandom) }.generateKey()
}

/**
 * v3.6.5 G1: In-memory session tracker enforcing configurable auto-lock timeouts.
 * Never persists unlocked keys to disk.
 */
@Keep
class NoteLockSessionManager(
    private val clockMs: () -> Long = System::currentTimeMillis
) {
    private val unlockedAt = ConcurrentHashMap<String, Long>()
    @Volatile var timeout: AutoLockTimeout = AutoLockTimeout.FIVE_MIN

    fun markUnlocked(noteId: String) {
        unlockedAt[noteId] = clockMs()
    }

    fun touch(noteId: String) {
        if (unlockedAt.containsKey(noteId)) {
            unlockedAt[noteId] = clockMs()
        }
    }

    fun lock(noteId: String) {
        unlockedAt.remove(noteId)
    }

    fun lockAll() {
        unlockedAt.clear()
    }

    fun isUnlocked(noteId: String): Boolean {
        val ts = unlockedAt[noteId] ?: return false
        val limit = timeout.durationMs
        if (limit < 0L) return true
        val elapsed = (clockMs() - ts).coerceAtLeast(0L)
        if (elapsed >= limit) {
            unlockedAt.remove(noteId)
            return false
        }
        return true
    }
}
