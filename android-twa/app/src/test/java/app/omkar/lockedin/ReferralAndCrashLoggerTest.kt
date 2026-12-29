package app.omkar.lockedin

import app.omkar.lockedin.nativeui.data.ReferralRepository
import app.omkar.lockedin.nativeui.data.ReferralSyncResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReferralAndCrashLoggerTest {

    @Test
    fun crashLoggerSanitizerRedactsTokensAndApiKeys() {
        val raw = buildString {
            append("Header: Bearer abc123.def456-ghi789\n")
            append("Key: AIzaSyDUMMYKEY1234567890abcdefghi\n")
            append("JWT: eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.abcdefghij123456\n")
            append("Normal line: NullPointerException at Foo.bar:42")
        }
        val clean = CrashLogger.sanitize(raw)
        assertFalse(clean.contains("abc123.def456"))
        assertFalse(clean.contains("AIzaSyDUMMYKEY"))
        assertFalse(clean.contains("eyJhbGciOiJIUzI1NiIs"))
        assertTrue(clean.contains("Bearer [REDACTED]"))
        assertTrue(clean.contains("[REDACTED]"))
        assertTrue(clean.contains("NullPointerException at Foo.bar:42"))
    }

    @Test
    fun referralErrorToastThrottlesToSixtySeconds() {
        ReferralRepository.resetErrorToastThrottleForTest()
        assertTrue(ReferralRepository.shouldShowErrorToast(nowMs = 100_000L))
        assertFalse(ReferralRepository.shouldShowErrorToast(nowMs = 130_000L))
        assertTrue(ReferralRepository.shouldShowErrorToast(nowMs = 160_000L))

        val err = ReferralSyncResult(success = false, error = "Could not refresh referral count — retry", isTransient = true)
        assertFalse(err.success)
        assertEquals(0, err.coinsAwarded)
        assertTrue(err.isTransient)
    }
}
