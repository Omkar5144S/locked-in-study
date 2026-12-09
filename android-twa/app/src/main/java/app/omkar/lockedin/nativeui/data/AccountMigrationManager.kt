package app.omkar.lockedin.nativeui.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.result.IntentSenderRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import app.omkar.lockedin.PresenceAuth
import app.omkar.lockedin.nativeui.data.LeaderboardRepository
import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

object AccountMigrationManager {
    private const val PREFS_AUTH = "lockedin_auth_onboarding_v1"
    private const val KEY_ONBOARDING_DISMISSED = "onboarding_auth_dismissed"
    private const val KEY_SIGNED_IN_EMAIL = "signed_in_email"
    private const val KEY_IS_GUEST = "is_guest_mode"
    private const val KEY_DRIVE_ACCESS_TOKEN = "drive_oauth_access_token"
    private const val DRIVE_BACKUP_NAME = "lockedin_backup.json"
    const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"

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

    fun getCachedDriveAccessToken(context: Context): String =
        context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE)
            .getString(KEY_DRIVE_ACCESS_TOKEN, "") ?: ""

    fun cacheDriveAccessToken(context: Context, token: String) {
        context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE).edit()
            .putString(KEY_DRIVE_ACCESS_TOKEN, token.trim())
            .apply()
    }

    fun clearDriveAccessToken(context: Context) {
        context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE).edit()
            .remove(KEY_DRIVE_ACCESS_TOKEN)
            .apply()
    }

    fun signOutToGuest(context: Context) {
        PresenceAuth.invalidateToken(context)
        context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE).edit()
            .remove(KEY_SIGNED_IN_EMAIL)
            .remove(KEY_DRIVE_ACCESS_TOKEN)
            .putBoolean(KEY_IS_GUEST, true)
            .apply()
    }

    fun getWebClientId(context: Context): String {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        return if (resId != 0) context.getString(resId).trim() else ""
    }

    /**
     * Attempts native Android Credential Manager Google Sign-In when `default_web_client_id`
     * is configured in resources. Returns `Result.failure` with a clear reason if cancelled,
     * unavailable, or unconfigured so caller can fall back or preserve guest mode.
     */
    suspend fun signInWithGoogleCredentialManager(activity: Activity): Result<String> {
        val webClientId = getWebClientId(activity)
        if (webClientId.isBlank()) {
            return Result.failure(IllegalStateException("WEB_CLIENT_ID_NOT_CONFIGURED"))
        }
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val credentialManager = CredentialManager.create(activity)
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                signInWithGoogleIdToken(activity, googleCred.idToken)
            } else {
                Result.failure(IllegalStateException("Unexpected credential type returned."))
            }
        } catch (_: GetCredentialCancellationException) {
            Result.failure(IllegalStateException("Google Sign-In cancelled. Offline guest mode remains active."))
        } catch (_: NoCredentialException) {
            Result.failure(IllegalStateException("NO_CREDENTIAL_AVAILABLE"))
        } catch (err: Exception) {
            Result.failure(IllegalStateException("Google Sign-In unavailable (${err.javaClass.simpleName})."))
        }
    }

    /**
     * Lightweight Google identity authorization (openid/email/profile only) without requiring
     * Google Drive scope just to sign in.
     */
    suspend fun requestGoogleIdentityAuthorization(
        activity: Activity,
        onResolutionRequired: (IntentSenderRequest) -> Unit
    ): Result<String> = suspendCancellableCoroutine { cont ->
        val authRequest = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope("openid"), Scope("email"), Scope("profile")))
            .build()
        Identity.getAuthorizationClient(activity)
            .authorize(authRequest)
            .addOnSuccessListener { result ->
                if (!cont.isActive) return@addOnSuccessListener
                val token = result.accessToken
                if (result.hasResolution() && result.pendingIntent != null) {
                    val intentSenderReq = IntentSenderRequest.Builder(result.pendingIntent!!.intentSender).build()
                    onResolutionRequired(intentSenderReq)
                    cont.resume(Result.success(""))
                } else if (!token.isNullOrBlank()) {
                    cont.resume(Result.success(token))
                } else {
                    cont.resume(Result.failure(IllegalStateException("Google Sign-In returned no token.")))
                }
            }
            .addOnFailureListener {
                if (cont.isActive) {
                    cont.resume(Result.failure(IllegalStateException("Google Sign-In unavailable on this device. Offline guest mode remains active.")))
                }
            }
    }

    /**
     * One-tap Google Drive `appDataFolder` OAuth2 authorization via Play Services Identity AuthorizationClient.
     * Returns the access token immediately if already granted, or invokes [onResolutionRequired] with an
     * IntentSenderRequest for the user to approve with one tap.
     */
    suspend fun requestDriveAppDataAuthorization(
        activity: Activity,
        onResolutionRequired: (IntentSenderRequest) -> Unit
    ): Result<String> = suspendCancellableCoroutine { cont ->
        val authRequest = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope("openid"), Scope("email"), Scope("profile"), Scope(DRIVE_APPDATA_SCOPE)))
            .build()
        Identity.getAuthorizationClient(activity)
            .authorize(authRequest)
            .addOnSuccessListener { result ->
                if (!cont.isActive) return@addOnSuccessListener
                val token = result.accessToken
                if (result.hasResolution() && result.pendingIntent != null) {
                    val intentSenderReq = IntentSenderRequest.Builder(result.pendingIntent!!.intentSender).build()
                    onResolutionRequired(intentSenderReq)
                    cont.resume(Result.success(""))
                } else if (!token.isNullOrBlank()) {
                    cacheDriveAccessToken(activity, token)
                    cont.resume(Result.success(token))
                } else {
                    cont.resume(Result.failure(IllegalStateException("Google Drive authorization returned no access token.")))
                }
            }
            .addOnFailureListener { err ->
                if (cont.isActive) {
                    cont.resume(Result.failure(err))
                }
            }
    }

    fun handleDriveAuthorizationResult(activity: Activity, data: Intent?): Result<String> {
        return runCatching {
            val authResult = Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(data)
            val token = authResult.accessToken
            if (token.isNullOrBlank()) {
                error("Google Drive authorization cancelled or no token granted.")
            }
            cacheDriveAccessToken(activity, token)
            token
        }
    }

    suspend fun signInWithGoogleIdToken(context: Context, idToken: String): Result<String> =
        signInWithGoogleToken(context, idToken, isIdToken = true)

    suspend fun signInWithGoogleAccessToken(context: Context, accessToken: String): Result<String> =
        signInWithGoogleToken(context, accessToken, isIdToken = false)

    private suspend fun signInWithGoogleToken(
        context: Context,
        token: String,
        isIdToken: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        if (PresenceAuth.getApiKey(context).isBlank()) {
            PresenceAuth.configure(context, LeaderboardRepository.WEB_API_KEY)
        }
        val apiKey = PresenceAuth.getApiKey(context)
        if (apiKey.isBlank()) return@withContext Result.failure(IllegalStateException("Firebase Auth is not configured."))

        val tokenParam = if (isIdToken) "id_token" else "access_token"
        val postBody = "$tokenParam=${java.net.URLEncoder.encode(token.trim(), "UTF-8")}&providerId=google.com"
        val guestIdToken = if (isGuestMode(context)) PresenceAuth.getIdToken(context) else null

        suspend fun attempt(linkToken: String?): JSONObject? {
            val body = JSONObject().put("postBody", postBody).put("requestUri", "http://localhost")
                .put("returnSecureToken", true).put("returnIdpCredential", true)
            if (!linkToken.isNullOrBlank()) body.put("idToken", linkToken)
            return postJson(
                "https://identitytoolkit.googleapis.com/v1/accounts:signInWithIdp?key=$apiKey",
                body.toString()
            )
        }

        var response = attempt(guestIdToken)
            ?: return@withContext Result.failure(IllegalStateException("Network unavailable. Offline guest mode remains active."))

        if (response.has("error") && !guestIdToken.isNullOrBlank()) {
            val rawCode = response.optJSONObject("error")?.optString("message").orEmpty()
            if (rawCode.contains("CREDENTIAL_ALREADY_IN_USE") ||
                rawCode.contains("EMAIL_EXISTS") ||
                rawCode.contains("FEDERATED_USER_ID_ALREADY_LINKED")
            ) {
                response = attempt(null)
                    ?: return@withContext Result.failure(IllegalStateException("Network unavailable. Offline guest mode remains active."))
            }
        }

        if (response.has("error")) {
            val rawCode = response.optJSONObject("error")?.optString("message") ?: "AUTH_FAILED"
            return@withContext Result.failure(IllegalStateException(mapFirebaseAuthError(rawCode)))
        }
        PresenceAuth.storeSession(context, response)
        context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE).edit()
            .putString(KEY_SIGNED_IN_EMAIL, response.optString("email", ""))
            .putBoolean(KEY_IS_GUEST, false).putBoolean(KEY_ONBOARDING_DISMISSED, true).apply()
        Result.success("Signed in with Google")
    }

    fun mapFirebaseAuthError(rawCode: String): String {
        val code = rawCode.substringBefore(" ").trim().uppercase()
        return when {
            code.contains("INVALID_IDP_RESPONSE") -> "Google credential rejected. Check Firebase Google provider & SHA-1/256 config."
            code.contains("OPERATION_NOT_ALLOWED") -> "Google Sign-In is disabled in Firebase Console."
            code.contains("USER_DISABLED") -> "This account has been disabled."
            code.contains("CREDENTIAL_ALREADY_IN_USE") || code.contains("EMAIL_EXISTS") ->
                "This Google account is already linked to another profile."
            code.contains("TOO_MANY_ATTEMPTS") -> "Too many sign-in attempts. Wait a moment and try again."
            code.contains("NETWORK") -> "Network unavailable. Offline guest mode remains active."
            else -> "Google Sign-In failed ($code). Offline guest mode remains active."
        }
    }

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
        PresenceAuth.storeSession(context, resp)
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
        return bundle.toString().toByteArray(Charsets.UTF_8)
    }

    fun restoreFromCompressedBackupBytes(context: Context, gzBytes: ByteArray): Result<String> {
        return runCatching {
            val raw = if (gzBytes.size >= 2 && gzBytes[0] == 0x1f.toByte() && gzBytes[1] == 0x8b.toByte()) {
                NotesStorage.gzipDecompress(gzBytes)
            } else gzBytes.toString(Charsets.UTF_8)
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
                write("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n".toByteArray())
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
            try {
                conn.outputStream.use { it.write(payload) }
                val code = conn.responseCode
                if (code == 401) {
                    clearDriveAccessToken(context)
                    error("Re-authorize Google Drive (session expired, HTTP 401).")
                }
                if (code !in 200..299) {
                    error("Drive upload failed (HTTP $code)")
                }
                "Uploaded ${gzBytes.size / 1024 + 1} KB backup to Drive appDataFolder."
            } finally {
                conn.disconnect()
            }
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
            val fileId = try {
                val listCode = listConn.responseCode
                if (listCode == 401) {
                    clearDriveAccessToken(context)
                    error("Re-authorize Google Drive (session expired, HTTP 401).")
                }
                if (listCode !in 200..299) {
                    error("Drive list failed (HTTP $listCode)")
                }
                val listJson = JSONObject(listConn.inputStream.bufferedReader().readText())
                val files = listJson.optJSONArray("files")
                if (files != null && files.length() > 0) files.optJSONObject(0)?.optString("id") else null
            } finally {
                listConn.disconnect()
            }
            if (fileId.isNullOrBlank()) error("No backup found in Drive appDataFolder.")

            val dlConn = (URL("https://www.googleapis.com/drive/v3/files/$fileId?alt=media").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Authorization", "Bearer $token")
                connectTimeout = 10_000
                readTimeout = 15_000
            }
            val gzBytes = try {
                val dlCode = dlConn.responseCode
                if (dlCode == 401) {
                    clearDriveAccessToken(context)
                    error("Re-authorize Google Drive (session expired, HTTP 401).")
                }
                if (dlCode !in 200..299) {
                    error("Drive download failed (HTTP $dlCode)")
                }
                dlConn.inputStream.readBytes()
            } finally {
                dlConn.disconnect()
            }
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
        try {
            conn.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            JSONObject(stream.bufferedReader().readText())
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}
