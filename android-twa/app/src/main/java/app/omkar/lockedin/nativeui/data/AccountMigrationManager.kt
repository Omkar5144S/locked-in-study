package app.omkar.lockedin.nativeui.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.util.Patterns
import androidx.activity.result.IntentSenderRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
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
import androidx.core.content.edit

object AccountMigrationManager {
    private const val PREFS_AUTH = "lockedin_auth_onboarding_v1"
    private const val KEY_ONBOARDING_DISMISSED = "onboarding_auth_dismissed"
    private const val KEY_SIGNED_IN_EMAIL = "signed_in_email"
    const val KEY_FIREBASE_UID = "firebase_uid"
    private const val KEY_IS_GUEST = "is_guest_mode"
    private const val KEY_DRIVE_ACCESS_TOKEN = "drive_oauth_access_token"
    private const val DRIVE_BACKUP_NAME = "lockedin_backup.json"
    const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"

    fun shouldShowFirstLaunchCard(context: Context): Boolean {
        val p = context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE)
        return !p.getBoolean(KEY_ONBOARDING_DISMISSED, false)
    }

    fun dismissFirstLaunchCard(context: Context, asGuest: Boolean = true) {
        context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE).edit { putBoolean(KEY_ONBOARDING_DISMISSED, true); putBoolean(KEY_IS_GUEST, asGuest) }
    }

    fun getSignedInEmail(context: Context): String =
        context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE)
            .getString(KEY_SIGNED_IN_EMAIL, "") ?: ""

    fun getFirebaseUid(context: Context): String =
        context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE)
            .getString(KEY_FIREBASE_UID, "") ?: ""

    fun setFirebaseUid(context: Context, uid: String) {
        context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE).edit {
            putString(KEY_FIREBASE_UID, uid.trim())
        }
    }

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
        context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE).edit { remove(KEY_DRIVE_ACCESS_TOKEN) }
    }

    fun shouldShowSignOut(signedInEmail: String): Boolean = signedInEmail.isNotBlank()

    fun signOutToGuest(context: Context) {
        AccountSyncManager.onSignedOut()
        SyncRepository.clearSyncStateOnSignOut(context)
        runCatching { FirebaseAuth.getInstance().signOut() }
        // Milestone C4 / H-04: BYOK keys are per-account secrets; wipe both stores on sign-out.
        runCatching { app.omkar.lockedin.nativeui.ai.AiKeyStore(context).clearAll() }
        runCatching { app.omkar.lockedin.nativeui.ai.ByokVault.clearAll(context) }
        PresenceAuth.invalidateToken(context)
        context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE).edit {
            remove(KEY_SIGNED_IN_EMAIL)
            remove(KEY_FIREBASE_UID)
            remove(KEY_DRIVE_ACCESS_TOKEN)
            putBoolean(KEY_IS_GUEST, true)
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
                val pending = result.pendingIntent
                if (result.hasResolution() && pending != null) {
                    val intentSenderReq = IntentSenderRequest.Builder(pending.intentSender).build()
                    onResolutionRequired(intentSenderReq)
                    cont.resume(Result.success(""))
                } else if (!token.isNullOrBlank()) {
                    cont.resume(Result.success(token))
                } else {
                    cont.resume(Result.failure(IllegalStateException("Google Sign-In returned no token.")))
                }
            }
            .addOnFailureListener { error ->
                if (cont.isActive) {
                    val apiEx = error as? com.google.android.gms.common.api.ApiException
                    val detail = if (apiEx != null) {
                        "Google Sign-In failed (code ${apiEx.statusCode}: ${apiEx.localizedMessage ?: "Play Services error"})."
                    } else {
                        error.localizedMessage ?: "Google Sign-In unavailable on this device. Offline guest mode remains active."
                    }
                    cont.resume(Result.failure(IllegalStateException(detail, error)))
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
                val pending = result.pendingIntent
                if (result.hasResolution() && pending != null) {
                    val intentSenderReq = IntentSenderRequest.Builder(pending.intentSender).build()
                    onResolutionRequired(intentSenderReq)
                    cont.resume(Result.success(""))
                } else if (!token.isNullOrBlank()) {
                    cacheDriveAccessToken(activity, token)
                    cont.resume(Result.success(token))
                } else {
                    cont.resume(Result.failure(IllegalStateException("Cloud backup authorization returned no access token.")))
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
                error("Cloud backup authorization cancelled or no token granted.")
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
        val localId = response.optString("localId", "").trim()
        // The Identity authorization flow currently returns a Google access token. Firebase
        // SDK must also own the session so Firestore attaches request.auth to every request.
        val firebaseCredential = if (isIdToken) {
            GoogleAuthProvider.getCredential(token.trim(), null)
        } else {
            GoogleAuthProvider.getCredential(null, token.trim())
        }
        val firebaseUid = try {
            suspendCancellableCoroutine<String> { cont ->
                FirebaseAuth.getInstance().signInWithCredential(firebaseCredential)
                    .addOnSuccessListener { result ->
                        val uid = result.user?.uid.orEmpty()
                        if (uid.isBlank()) cont.resumeWith(Result.failure(IllegalStateException("Firebase sign-in returned no user.")))
                        else cont.resume(uid)
                    }
                    .addOnFailureListener { error ->
                        if (cont.isActive) cont.resumeWith(Result.failure(error))
                    }
            }
        } catch (error: Exception) {
            return@withContext Result.failure(
                IllegalStateException("Firebase authentication failed: ${error.localizedMessage ?: "sign in again"}", error)
            )
        }
        if (localId.isNotBlank() && localId != firebaseUid) {
            android.util.Log.w("SyncAuth", "Auth UID mismatch REST=$localId SDK=$firebaseUid; using SDK UID")
        }
        context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE).edit()
            .putString(KEY_SIGNED_IN_EMAIL, response.optString("email", ""))
            .putString(KEY_FIREBASE_UID, firebaseUid)
            .putBoolean(KEY_IS_GUEST, false).putBoolean(KEY_ONBOARDING_DISMISSED, true).apply()
        // Guest-to-Google migration: merge whatever this device accumulated as a guest into
        // the account document, then keep pushing changes to it.
        AccountSyncManager.onSignedIn(context)
        FirestoreSyncManager.onSignedIn(context)
        Result.success("Signed in with Google")
    }

    fun mapFirebaseAuthError(rawCode: String): String {
        val code = rawCode.substringBefore(" ").trim().uppercase()
        return when {
            code.contains("INVALID_IDP_RESPONSE") ->
                "Google rejected the sign-in. The app's signing key is not registered in Google Cloud. See Settings → Diagnostics."
            code.contains("DEVELOPER_ERROR") ->
                "Sign-in is misconfigured. The SHA-1 fingerprint is missing in Google Cloud."
            code.contains("OPERATION_NOT_ALLOWED") ->
                "Google sign-in is disabled for this project."
            code.contains("USER_DISABLED") -> "This account has been disabled."
            code.contains("CREDENTIAL_ALREADY_IN_USE") || code.contains("EMAIL_EXISTS") ->
                "This Google account is already linked to another profile."
            code.contains("TOO_MANY_ATTEMPTS") -> "Too many sign-in attempts. Wait a moment and try again."
            code.contains("NETWORK") -> "No internet. Try again when you are online."
            code.contains("WEAK_PASSWORD") -> "Password is too weak. Use 6+ characters."
            code.contains("INVALID_EMAIL") -> "Please enter a valid email address."
            else -> "Sign-in failed. Offline guest mode remains active."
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
            return@withContext Result.failure(IllegalStateException("Firebase Auth is not configured."))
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
            return@withContext Result.failure(IllegalStateException(mapFirebaseAuthError(msg)))
        }
        PresenceAuth.storeSession(context, resp)
        val firebaseUser = try {
            suspendCancellableCoroutine<com.google.firebase.auth.FirebaseUser> { cont ->
                FirebaseAuth.getInstance().signInWithEmailAndPassword(cleanEmail, password)
                    .addOnSuccessListener { result ->
                        val user = result.user
                        if (user == null) cont.resumeWith(Result.failure(IllegalStateException("Firebase sign-in returned no user.")))
                        else cont.resume(user)
                    }
                    .addOnFailureListener { error ->
                        if (cont.isActive) cont.resumeWith(Result.failure(error))
                    }
            }
        } catch (error: Exception) {
            return@withContext Result.failure(IllegalStateException("Firebase authentication failed: ${error.localizedMessage ?: "sign in again"}", error))
        }
        context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE).edit {
            putString(KEY_SIGNED_IN_EMAIL, cleanEmail)
            putString(KEY_FIREBASE_UID, firebaseUser.uid)
            putBoolean(KEY_IS_GUEST, false)
            putBoolean(KEY_ONBOARDING_DISMISSED, true)
        }
        // Link or sign-in succeeded: merge local guest progress into the account, never the
        // other way round, then keep the account document up to date.
        AccountSyncManager.onSignedIn(context)
        FirestoreSyncManager.onSignedIn(context)
        Result.success("Signed in as $cleanEmail")
    }

    /**
     * Sends a password-reset email via Firebase Identity Toolkit `accounts:sendOobCode`.
     * Never reveals whether the email is registered (endpoint handles that server-side).
     */
    suspend fun sendPasswordReset(context: Context, email: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid email address."))
        }
        val apiKey = PresenceAuth.getApiKey(context)
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Firebase Auth is not configured."))
        }
        val body = JSONObject().apply {
            put("requestType", "PASSWORD_RESET")
            put("email", cleanEmail)
        }
        val resp = postJson("https://identitytoolkit.googleapis.com/v1/accounts:sendOobCode?key=$apiKey", body.toString())
            ?: return@withContext Result.failure(IllegalStateException("Network error contacting Firebase Auth."))
        if (resp.has("error")) {
            val msg = resp.optJSONObject("error")?.optString("message") ?: "Password reset failed"
            return@withContext Result.failure(IllegalStateException(mapFirebaseAuthError(msg)))
        }
        Result.success("Password reset link sent to $cleanEmail")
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
            return@withContext Result.failure(IllegalArgumentException("Cloud account token required."))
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
                    error("Re-authorize Cloud account (session expired, HTTP 401).")
                }
                if (code !in 200..299) {
                    error("Cloud backup upload failed (HTTP $code)")
                }
                "Uploaded ${gzBytes.size / 1024 + 1} KB backup to Cloud."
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
            return@withContext Result.failure(IllegalArgumentException("Cloud account token required."))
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
                    error("Re-authorize Cloud account (session expired, HTTP 401).")
                }
                if (listCode !in 200..299) {
                    error("Cloud backup list failed (HTTP $listCode)")
                }
                val listJson = JSONObject(listConn.inputStream.bufferedReader().readText())
                val files = listJson.optJSONArray("files")
                if (files != null && files.length() > 0) files.optJSONObject(0)?.optString("id") else null
            } finally {
                listConn.disconnect()
            }
            if (fileId.isNullOrBlank()) error("No backup found in Cloud.")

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
                    error("Re-authorize Cloud account (session expired, HTTP 401).")
                }
                if (dlCode !in 200..299) {
                    error("Cloud backup download failed (HTTP $dlCode)")
                }
                dlConn.inputStream.readBytes()
            } finally {
                dlConn.disconnect()
            }
            restoreFromCompressedBackupBytes(context, gzBytes).getOrThrow()
        }
    }

    sealed class DeleteAccountResult {
        /** Cloud data deleted and the Firebase Auth account deleted (or guest: both skipped). */
        data object Success : DeleteAccountResult()

        /** Cloud data was deleted, but Auth refused: the user must sign in again and retry. */
        data class RequiresRecentLogin(val cloudDeleted: Boolean) : DeleteAccountResult()

        /** Nothing was deleted (caller keeps the session so the user can retry). */
        data class Failure(val message: String) : DeleteAccountResult()
    }

    internal var sessionTokenAndUidProvider: (Context) -> Pair<String, String> = { ctx ->
        val token = PresenceAuth.getIdToken(ctx).orEmpty()
        val uid = PresenceAuth.getUid(ctx).ifBlank { PresenceAuth.uidFromIdToken(token) }
        token to uid
    }

    internal var cloudDeleter: suspend (Context, String, String) -> Boolean = { ctx, uid, token ->
        ProgressSyncRepository.deleteAllCloudData(ctx, uid, token)
    }

    internal var authAccountDeleter: (apiKey: String, idToken: String) -> JSONObject? = { apiKey, idToken ->
        val body = JSONObject().put("idToken", idToken)
        postJson(
            "https://identitytoolkit.googleapis.com/v1/accounts:delete?key=$apiKey",
            body.toString()
        )
    }

    internal var localDataClearer: suspend (Context) -> Unit = { ctx ->
        clearLocalUserData(ctx)
    }

    internal fun resetDeleteHooksForTest() {
        sessionTokenAndUidProvider = { ctx ->
            val token = PresenceAuth.getIdToken(ctx).orEmpty()
            val uid = PresenceAuth.getUid(ctx).ifBlank { PresenceAuth.uidFromIdToken(token) }
            token to uid
        }
        cloudDeleter = { ctx, uid, token -> ProgressSyncRepository.deleteAllCloudData(ctx, uid, token) }
        authAccountDeleter = { apiKey, idToken ->
            val body = JSONObject().put("idToken", idToken)
            postJson(
                "https://identitytoolkit.googleapis.com/v1/accounts:delete?key=$apiKey",
                body.toString()
            )
        }
        localDataClearer = { ctx -> clearLocalUserData(ctx) }
    }

    /**
     * Deletes all cloud data first (while the token is valid), then the Firebase Auth account
     * via `accounts:delete`, then clears local data only on success.
     * Guest mode skips cloud + auth entirely.
     */
    suspend fun deleteAccount(context: Context): DeleteAccountResult = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        if (getSignedInEmail(appCtx).isBlank() || isGuestMode(appCtx)) {
            return@withContext DeleteAccountResult.Success
        }
        if (PresenceAuth.getApiKey(appCtx).isBlank()) {
            PresenceAuth.configure(appCtx, LeaderboardRepository.WEB_API_KEY)
        }
        val apiKey = PresenceAuth.getApiKey(appCtx)
        if (apiKey.isBlank()) {
            return@withContext DeleteAccountResult.Failure("Firebase Auth is not configured.")
        }
        val (token, uid) = sessionTokenAndUidProvider(appCtx)
        if (token.isBlank() || uid.isBlank()) {
            return@withContext DeleteAccountResult.Failure("No signed-in session to delete.")
        }

        val cloudDeleted = cloudDeleter(appCtx, uid, token)
        if (!cloudDeleted) {
            return@withContext DeleteAccountResult.Failure("Cloud deletion failed. Please try again.")
        }

        val resp = authAccountDeleter(apiKey, token)
            ?: return@withContext DeleteAccountResult.Failure("Network error contacting Firebase Auth.")

        if (resp.has("error")) {
            val rawCode = resp.optJSONObject("error")?.optString("message", "").orEmpty().uppercase()
            if (rawCode.contains("REQUIRES_RECENT_LOGIN")) {
                return@withContext DeleteAccountResult.RequiresRecentLogin(cloudDeleted = true)
            }
            return@withContext DeleteAccountResult.Failure(mapFirebaseAuthError(rawCode))
        }
        localDataClearer(appCtx)
        DeleteAccountResult.Success
    }

    /**
     * Clears local credentials, keys, auth prefs, and Room user rows after cloud+auth deletion succeeds.
     */
    internal suspend fun clearLocalUserData(
        context: Context,
        databaseOverride: app.omkar.lockedin.data.db.AppDatabase? = null
    ) = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        runCatching { app.omkar.lockedin.nativeui.ai.ByokVault.clearAll(appCtx) }
        runCatching { app.omkar.lockedin.nativeui.ai.AiKeyStore(appCtx).clearAll() }
        runCatching { PresenceAuth.invalidateToken(appCtx) }
        runCatching {
            appCtx.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE).edit(commit = true) { clear() }
        }
        runCatching {
            val appDb = databaseOverride ?: (appCtx as? app.omkar.lockedin.Application)?.container?.database
            if (appDb != null) {
                appDb.clearAllTables()
            } else {
                val db = app.omkar.lockedin.data.db.AppDatabase.build(appCtx)
                try {
                    db.clearAllTables()
                } finally {
                    db.close()
                }
            }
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
