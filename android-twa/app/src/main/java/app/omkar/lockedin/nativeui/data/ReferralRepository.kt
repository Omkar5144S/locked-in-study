package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.Intent
import app.omkar.lockedin.PresenceAuth
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.home.FocusViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import androidx.core.content.edit

data class ReferralSyncResult(
    val success: Boolean,
    val coinsAwarded: Int = 0,
    val error: String? = null,
    val isTransient: Boolean = false
)

/**
 * Coordinates one-level referrals with Firestore REST under `users/{userId}`
 * and awards coins in [EconomyAndPetStore].
 */
object ReferralRepository {

    private const val PROJECT_ID = "my-study-project-c37cd"
    private const val BASE_URL =
        "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/(default)/documents"
    private const val PREFS_REFERRAL = "lockedin_referral_prefs"

    private const val KEY_PENDING_CODE = "pending_referral_code"
    private const val KEY_CLAIMED = "referral_claimed"
    private const val KEY_HAS_SESSION = "has_completed_session"
    private const val KEY_REWARDED_COUNT = "rewarded_referral_count"
    private const val KEY_KNOWN_COUNT = "known_referral_count"
    private const val ERROR_TOAST_THROTTLE_MS = 60_000L

    @Volatile
    private var lastErrorToastMs: Long = 0L

    fun shouldShowErrorToast(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (nowMs - lastErrorToastMs < ERROR_TOAST_THROTTLE_MS) return false
        lastErrorToastMs = nowMs
        return true
    }

    internal fun resetErrorToastThrottleForTest() {
        lastErrorToastMs = 0L
    }

    @Volatile
    internal var referralCountFetcher: (uid: String, token: String) -> Int? = { uid, token ->
        fetchReferralCount(uid, token)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_REFERRAL, Context.MODE_PRIVATE)

    fun getMyInviteCode(context: Context): String {
        val uid = PresenceAuth.getUid(context)
        if (uid.isNotBlank()) return ReferralLogic.deriveInviteCode(uid)
        val guestUid = PresenceAuth.getOrCreateGuestUid(context)
        return ReferralLogic.deriveInviteCode(guestUid)
    }

    fun getKnownReferralCount(context: Context): Int =
        prefs(context).getInt(KEY_KNOWN_COUNT, 0).coerceIn(0, ReferralLogic.MAX_REFERRALS)

    fun getPendingReferralCode(context: Context): String =
        prefs(context).getString(KEY_PENDING_CODE, "") ?: ""

    fun isReferralClaimed(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CLAIMED, false)

    fun savePendingReferralCode(context: Context, rawCode: String): Result<String> {
        val normalized = ReferralLogic.normalizeCode(rawCode)
        if (!ReferralLogic.isValidCodeFormat(normalized)) {
            return Result.failure(IllegalArgumentException(context.getString(R.string.referral_err_invalid_code)))
        }
        val uid = PresenceAuth.getUid(context).ifBlank { PresenceAuth.getOrCreateGuestUid(context) }
        if (ReferralLogic.isSelfReferral(uid, normalized)) {
            return Result.failure(IllegalArgumentException(context.getString(R.string.referral_err_self)))
        }
        if (isReferralClaimed(context)) {
            return Result.failure(IllegalArgumentException(context.getString(R.string.referral_err_already_claimed)))
        }
        prefs(context).edit { putString(KEY_PENDING_CODE, normalized) }
        return Result.success(normalized)
    }

    fun shareInviteCode(context: Context) {
        val code = getMyInviteCode(context)
        if (code.isBlank()) return
        val message = ReferralLogic.buildShareMessage(code)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        context.startActivity(
            Intent.createChooser(intent, context.getString(R.string.referral_share_chooser))
        )
    }

    /**
     * Marks that the user has completed at least one focus session, then attempts to
     * claim any pending onboarding referral code in Firestore.
     */
    suspend fun onFocusSessionCompleted(context: Context): Int = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        prefs(appCtx).edit { putBoolean(KEY_HAS_SESSION, true) }

        val pendingCode = getPendingReferralCode(appCtx)
        if (pendingCode.isBlank() || isReferralClaimed(appCtx)) {
            return@withContext 0
        }

        val token = PresenceAuth.getIdToken(appCtx) ?: return@withContext 0
        val uid = PresenceAuth.getUid(appCtx)
        if (uid.isBlank()) return@withContext 0

        if (!ReferralLogic.canCompleteReferral(
                currentUid = uid,
                enteredCode = pendingCode,
                alreadyClaimed = isReferralClaimed(appCtx),
                hasCompletedSession = true
            )
        ) {
            return@withContext 0
        }

        ensureUserProfileDoc(appCtx, uid, token)

        val referrerUid = findUidByInviteCode(pendingCode, token) ?: return@withContext 0
        if (referrerUid == uid) return@withContext 0

        val created = createReferralDoc(referrerUid, uid, pendingCode, token)
        if (!created) return@withContext 0

        markReferredOnMyUserDoc(appCtx, uid, referrerUid, token)
        prefs(appCtx).edit { putBoolean(KEY_CLAIMED, true); remove(KEY_PENDING_CODE) }

        EconomyAndPetStore.awardReferralCoins(appCtx, ReferralLogic.REFERRAL_REWARD_COINS)
    }

    /**
     * Registers the current user's inviteCode on `users/{uid}` and awards coins for any
     * newly verified referrals in `users/{uid}/referrals` (capped at 10).
     * Retries once internally on transient failure before returning an error result.
     */
    suspend fun syncReferrerRewards(context: Context): ReferralSyncResult = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val token = PresenceAuth.getIdToken(appCtx)
            ?: return@withContext ReferralSyncResult(success = false, error = "Sign in required")
        val uid = PresenceAuth.getUid(appCtx)
        if (uid.isBlank()) {
            return@withContext ReferralSyncResult(success = false, error = "Sign in required")
        }

        ensureUserProfileDoc(appCtx, uid, token)

        var verifiedCount = referralCountFetcher(uid, token)
        if (verifiedCount == null) {
            // Retry once internally on transient network failure.
            verifiedCount = referralCountFetcher(uid, token)
        }
        if (verifiedCount == null) {
            return@withContext ReferralSyncResult(
                success = false,
                error = "Could not refresh referral count — retry",
                isTransient = true
            )
        }
        val p = prefs(appCtx)
        val alreadyRewarded = p.getInt(KEY_REWARDED_COUNT, 0)
        val newReferrals = ReferralLogic.countNewRewardableReferrals(verifiedCount, alreadyRewarded)
        val cappedTotal = verifiedCount.coerceIn(0, ReferralLogic.MAX_REFERRALS)

        p.edit()
            .putInt(KEY_KNOWN_COUNT, cappedTotal)
            .putInt(KEY_REWARDED_COUNT, (alreadyRewarded + newReferrals).coerceAtMost(ReferralLogic.MAX_REFERRALS))
            .apply()

        updateUserReferralCount(appCtx, uid, cappedTotal, token)

        val coins = if (newReferrals > 0) {
            EconomyAndPetStore.awardReferralCoins(appCtx, newReferrals * ReferralLogic.REFERRAL_REWARD_COINS)
        } else {
            0
        }
        ReferralSyncResult(success = true, coinsAwarded = coins)
    }

    private fun ensureUserProfileDoc(context: Context, uid: String, token: String) {
        val inviteCode = ReferralLogic.deriveInviteCode(uid)
        val name = context.getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE)
            .getString("user_name", "")?.trim().orEmpty()
            .ifBlank { "Student" }
            .take(50)
        val now = System.currentTimeMillis()

        val existing = getJson("$BASE_URL/users/$uid", token)
        val fields = JSONObject().apply {
            put("displayName", str(name))
            put("uid", str(uid))
            put("inviteCode", str(inviteCode))
            put("updatedAt", num(now))
            if (existing == null) {
                put("createdAt", num(now))
                put("referralCount", num(0))
            }
        }
        val mask = if (existing == null) {
            "updateMask.fieldPaths=displayName&updateMask.fieldPaths=uid&updateMask.fieldPaths=inviteCode&updateMask.fieldPaths=updatedAt&updateMask.fieldPaths=createdAt&updateMask.fieldPaths=referralCount"
        } else {
            "updateMask.fieldPaths=displayName&updateMask.fieldPaths=uid&updateMask.fieldPaths=inviteCode&updateMask.fieldPaths=updatedAt"
        }
        patchJson("$BASE_URL/users/$uid?$mask", JSONObject().put("fields", fields).toString(), token)
    }

    private fun findUidByInviteCode(code: String, token: String): String? {
        val queryBody = JSONObject().put(
            "structuredQuery",
            JSONObject()
                .put("from", JSONArray().put(JSONObject().put("collectionId", "users")))
                .put(
                    "where",
                    JSONObject().put(
                        "fieldFilter",
                        JSONObject()
                            .put("field", JSONObject().put("fieldPath", "inviteCode"))
                            .put("op", "EQUAL")
                            .put("value", str(code))
                    )
                )
                .put("limit", 1)
        )
        val resp = postJson("$BASE_URL:runQuery", queryBody.toString(), token) ?: return null
        val arr = runCatching { JSONArray(resp) }.getOrNull() ?: return null
        for (i in 0 until arr.length()) {
            val doc = arr.optJSONObject(i)?.optJSONObject("document") ?: continue
            val name = doc.optString("name", "")
            val uid = name.substringAfterLast('/', "")
            if (uid.isNotBlank()) return uid
        }
        return null
    }

    private fun createReferralDoc(
        referrerUid: String,
        referredUid: String,
        inviteCode: String,
        token: String
    ): Boolean {
        val now = System.currentTimeMillis()
        val fields = JSONObject().apply {
            put("referredUid", str(referredUid))
            put("inviteCode", str(inviteCode))
            put("createdAt", num(now))
        }
        val body = JSONObject().put("fields", fields).toString()
        val url = "$BASE_URL/users/$referrerUid/referrals/$referredUid"
        val code = patchJsonStatus(url, body, token)
        return code in 200..299
    }

    private fun markReferredOnMyUserDoc(
        context: Context,
        myUid: String,
        referrerUid: String,
        token: String
    ) {
        val now = System.currentTimeMillis()
        val fields = JSONObject().apply {
            put("referredByUid", str(referrerUid))
            put("referralCompleted", JSONObject().put("booleanValue", true))
            put("updatedAt", num(now))
        }
        val mask = "updateMask.fieldPaths=referredByUid&updateMask.fieldPaths=referralCompleted&updateMask.fieldPaths=updatedAt"
        patchJson("$BASE_URL/users/$myUid?$mask", JSONObject().put("fields", fields).toString(), token)
    }

    private fun fetchReferralCount(uid: String, token: String): Int? {
        val resp = getJson("$BASE_URL/users/$uid/referrals?pageSize=${ReferralLogic.MAX_REFERRALS}", token)
            ?: return null
        val obj = runCatching { JSONObject(resp) }.getOrNull() ?: return 0
        val docs = obj.optJSONArray("documents") ?: return 0
        return docs.length().coerceIn(0, ReferralLogic.MAX_REFERRALS)
    }

    private fun updateUserReferralCount(context: Context, uid: String, count: Int, token: String) {
        val now = System.currentTimeMillis()
        val fields = JSONObject().apply {
            put("referralCount", num(count.toLong()))
            put("updatedAt", num(now))
        }
        val mask = "updateMask.fieldPaths=referralCount&updateMask.fieldPaths=updatedAt"
        patchJson("$BASE_URL/users/$uid?$mask", JSONObject().put("fields", fields).toString(), token)
    }

    private fun str(value: String) = JSONObject().put("stringValue", value)
    private fun num(value: Long) = JSONObject().put("integerValue", value.toString())

    private fun getJson(urlStr: String, token: String): String? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Authorization", "Bearer $token")
        }
        try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(StandardCharsets.UTF_8).readText()
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun postJson(urlStr: String, body: String, token: String): String? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Authorization", "Bearer $token")
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(StandardCharsets.UTF_8).readText()
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun patchJson(urlStr: String, body: String, token: String): Boolean =
        patchJsonStatus(urlStr, body, token) in 200..299

    private fun patchJsonStatus(urlStr: String, body: String, token: String): Int = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "PATCH"
            doOutput = true
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Authorization", "Bearer $token")
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
            conn.responseCode
        } finally {
            conn.disconnect()
        }
    }.getOrDefault(-1)
}
