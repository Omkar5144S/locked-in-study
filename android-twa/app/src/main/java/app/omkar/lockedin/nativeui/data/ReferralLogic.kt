package app.omkar.lockedin.nativeui.data

import java.security.MessageDigest

/**
 * Pure one-level referral logic with no Android dependencies for JVM unit testing.
 *
 * Rules:
 * - Invite code is deterministically derived from the user's UID (not stored separately).
 * - Both referrer and referred user earn coins in the existing coin economy.
 * - Referral only counts after the new user completes at least one focus session.
 * - Cap at [MAX_REFERRALS] (10) successful referrals per user.
 * - One level only (no multi-level / pyramid rewards).
 */
object ReferralLogic {
    const val MAX_REFERRALS = 10
    const val REFERRAL_REWARD_COINS = 100
    const val CODE_LENGTH = 6
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun deriveInviteCode(uid: String): String {
        val clean = uid.trim()
        if (clean.isEmpty()) return ""
        val digest = MessageDigest.getInstance("SHA-256").digest(clean.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(CODE_LENGTH)
        for (i in 0 until CODE_LENGTH) {
            val idx = (digest[i].toInt() and 0xFF) % ALPHABET.length
            sb.append(ALPHABET[idx])
        }
        return sb.toString()
    }

    fun normalizeCode(raw: String): String =
        raw.trim()
            .uppercase()
            .filter { it in 'A'..'Z' || it in '0'..'9' }
            .take(CODE_LENGTH)

    fun isValidCodeFormat(code: String): Boolean =
        code.length == CODE_LENGTH && code.all { it in ALPHABET }

    fun buildShareMessage(code: String): String =
        "Join me on LOCKED-IN — code ${normalizeCode(code)}"

    fun isSelfReferral(currentUid: String, enteredCode: String): Boolean {
        if (currentUid.isBlank()) return false
        val normalized = normalizeCode(enteredCode)
        return normalized.isNotEmpty() && normalized == deriveInviteCode(currentUid)
    }

    /**
     * Returns true only when the user has a valid non-self referral code, has not already
     * claimed a referral reward, and has completed at least one focus session.
     */
    fun canCompleteReferral(
        currentUid: String,
        enteredCode: String,
        alreadyClaimed: Boolean,
        hasCompletedSession: Boolean
    ): Boolean {
        val normalized = normalizeCode(enteredCode)
        if (!isValidCodeFormat(normalized)) return false
        if (alreadyClaimed) return false
        if (!hasCompletedSession) return false
        if (isSelfReferral(currentUid, normalized)) return false
        return true
    }

    /**
     * Computes how many newly verified referrals can be rewarded without exceeding [MAX_REFERRALS].
     */
    fun countNewRewardableReferrals(totalVerifiedCount: Int, alreadyRewardedCount: Int): Int {
        val cappedTotal = totalVerifiedCount.coerceIn(0, MAX_REFERRALS)
        val safeRewarded = alreadyRewardedCount.coerceIn(0, MAX_REFERRALS)
        return (cappedTotal - safeRewarded).coerceAtLeast(0)
    }
}
