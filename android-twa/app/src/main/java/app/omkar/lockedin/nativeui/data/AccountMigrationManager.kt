package app.omkar.lockedin.nativeui.data

import android.content.Context
import app.omkar.lockedin.PresenceAuth
import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

object AccountMigrationManager {
    private const val PREFS_AUTH = "lockedin_auth_onboarding_v1"
    private const val KEY_ONBOARDING_DISMISSED = "onboarding_auth_dismissed"
    private const val KEY_SIGNED_IN_EMAIL = "signed_in_email"
    private const val KEY_IS_GUEST = "is_guest_mode"
    private const val DRIVE_BACKUP_NAME = "lockedin_backup.json.gz"

    fun shouldShowFirstLaunchCard(context: Context): Boolean {
        val p = context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE)
        return !p.getBoolean(KEY_ONBOARDING_DISMISSED, false)
    }

    fun dismissFirstLaunchCard(context: Context, asGuest: Boolean = true) {
        context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ONBOARDING_DISMISSED, true)
            .putBoolean(KEY_IS_GUEST, asGuest)
            .apply()
    }

    fun getSignedInEmail(context: Context): String =
        context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE)
            .getString(KEY_SIGNED_IN_EMAIL, "") ?: ""

    fun isGuestMode(context: Context): Boolean =
        context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE)
            .getBoolean(KEY_IS_GUEST, true)

    suspend fun linkGuestOrSignIn(
        context: Context,
        email: String,
        password: String,
        createNew: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || password.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid email and 6+ char password."))
        }
        val apiKey = PresenceAuth.getApiKey(context)
        if (apiKey.isBlank()) {
            // Save local identity offline even before Firebase key is configured
            context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE).edit()
                .putString(KEY_SIGNED_IN_EMAIL, cleanEmail)
                .putBoolean(KEY_IS_GUEST, false)
                .putBoolean(KEY_ONBOARDING_DISMISSED, true)
                .apply()
            return@withContext Result.success("Saved account locally ($cleanEmail).")
        }

        val currentToken = PresenceAuth.getIdToken(context)
        val endpoint: String
        val body = JSONObject().apply {
            put("email", cleanEmail)
            put("password", password)
            put("returnSecureToken", true)
        }
        if (createNew && !currentToken.isNullOrBlank()) {
            // Link anonymous/guest account via Firebase accounts:update
            endpoint = "https://identitytoolkit.googleapis.com/v1/accounts:update?key=$apiKey"
            body.put("idToken", currentToken)
        } else if (createNew) {
            endpoint = "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$apiKey"
        } else {
            endpoint = "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=$apiKey"
        }

        val resp = postJson(endpoint, body.toString())
            ?: return@withContext Result.failure(IllegalStateException("Network error contacting Firebase Auth."))
        if (resp.has("error")) {
            val msg = resp.optJSONObject("error")?.optString("message") ?: "Auth failed"
            return@withContext Result.failure(IllegalStateException(msg))
        }
        context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE).edit()
            .putString(KEY_SIGNED_IN_EMAIL, cleanEmail)
            .putBoolean(KEY_IS_GUEST, false)
            .putBoolean(KEY_ONBOARDING_DISMISSED, true)
            .apply()
        Result.success("Signed in as $cleanEmail")
    }

    fun buildCompressedBackupBytes(context: Context): ByteArray {
        val bundle = JSONObject().apply {
            put("schema", "lockedin_drive_backup_v1")
            put("exportedAtMs", System.currentTimeMillis())
            put("economy", JSONObject(EconomyAndPetStore.exportBackupJson(context)))
            put("notebooks", NotesStorage.exportAllDecksJson(context))
        }
        return NotesStorage.gzipCompress(bundle.toString())
    }

    fun restoreFromCompressedBackupBytes(context: Context, gzBytes: ByteArray): Result<String> {
        return runCatching {
            val raw = NotesStorage.gzipDecompress(gzBytes)
            val obj = JSONObject(raw)
            if (obj.optString("schema") != "lockedin_drive_backup_v1") {
                error("Invalid backup archive.")
            }
            obj.optJSONObject("economy")?.let { eco ->
                EconomyAndPetStore.importBackupJson(context, eco.toString())
            }
            obj.optJSONObject("notebooks")?.let { nb ->
                NotesStorage.importAllDecksJson(context, nb)
            }
            "Restored notebooks & profile from .json.gz backup."
        }
    }

    suspend fun uploadBackupToGoogleDriveAppData(
        context: Context,
        oauthAccessToken: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val token = oauthAccessToken.trim()
        if (token.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Google Drive OAuth token required."))
        }
        runCatching {
            val gzBytes = buildCompressedBackupBytes(context)
            val boundary = "lockedin_boundary_${System.currentTimeMillis()}"
            val metadata = JSONObject().apply {
                put("name", DRIVE_BACKUP_NAME)
                put("parents", org.json.JSONArray(listOf("appDataFolder")))
            }.toString()

            val payload = ByteArrayOutputStream().apply {
                write("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$metadata\r\n".toByteArray())
                write("--$boundary\r\nContent-Type: application/gzip\r\n\r\n".toByteArray())
                write(gzBytes)
                write("\r\n--$boundary--\r\n".toByteArray())
            }.toByteArray()

            val conn = (URL("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
                connectTimeout = 10_000
                readTimeout = 15_000
            }
            conn.outputStream.use { it.write(payload) }
            val code = conn.responseCode
            if (code !in 200..299) {
                error("Drive upload failed (HTTP $code)")
            }
            "Uploaded ${gzBytes.size / 1024 + 1} KB compressed backup to Drive appDataFolder."
        }
    }

    suspend fun restoreBackupFromGoogleDriveAppData(
        context: Context,
        oauthAccessToken: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val token = oauthAccessToken.trim()
        if (token.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Google Drive OAuth token required."))
        }
        runCatching {
            val listUrl = "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&q=name%3D%27$DRIVE_BACKUP_NAME%27&orderBy=modifiedTime%20desc&pageSize=1"
            val listConn = (URL(listUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Authorization", "Bearer $token")
                connectTimeout = 10_000
                readTimeout = 10_000
            }
            if (listConn.responseCode !in 200..299) {
                error("Drive list failed (HTTP ${listConn.responseCode})")
            }
            val listJson = JSONObject(listConn.inputStream.bufferedReader().readText())
            val files = listJson.optJSONArray("files")
            val fileId = if (files != null && files.length() > 0) files.optJSONObject(0)?.optString("id") else null
            if (fileId.isNullOrBlank()) error("No backup found in Drive appDataFolder.")

            val dlConn = (URL("https://www.googleapis.com/drive/v3/files/$fileId?alt=media").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Authorization", "Bearer $token")
                connectTimeout = 10_000
                readTimeout = 15_000
            }
            if (dlConn.responseCode !in 200..299) {
                error("Drive download failed (HTTP ${dlConn.responseCode})")
            }
            val gzBytes = dlConn.inputStream.readBytes()
            restoreFromCompressedBackupBytes(context, gzBytes).getOrThrow()
        }
    }

    private fun postJson(urlStr: String, jsonBody: String): JSONObject? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            connectTimeout = 10_000
            readTimeout = 10_000
        }
        conn.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        JSONObject(stream.bufferedReader().readText())
    }.getOrNull()
}
