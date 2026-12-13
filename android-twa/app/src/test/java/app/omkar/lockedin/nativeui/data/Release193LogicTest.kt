package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Release193LogicTest {

    @Test
    fun signOutHiddenWhenGuestAndVisibleWhenSignedIn() {
        assertFalse(AccountMigrationManager.shouldShowSignOut(""))
        assertFalse(AccountMigrationManager.shouldShowSignOut("   "))
        assertTrue(AccountMigrationManager.shouldShowSignOut("student@example.com"))
    }

    @Test
    fun firebaseAuthErrorsMapWithoutExposingRawCodes() {
        val idpMsg = AccountMigrationManager.mapFirebaseAuthError("INVALID_IDP_RESPONSE")
        assertTrue(idpMsg.contains("Settings → Diagnostics"))
        assertFalse(idpMsg.contains("INVALID_IDP_RESPONSE"))

        val devMsg = AccountMigrationManager.mapFirebaseAuthError("DEVELOPER_ERROR")
        assertTrue(devMsg.contains("SHA-1"))
        assertFalse(devMsg.contains("DEVELOPER_ERROR"))

        val unknownMsg = AccountMigrationManager.mapFirebaseAuthError("SOME_WEIRD_INTERNAL_CODE")
        assertFalse(unknownMsg.contains("SOME_WEIRD_INTERNAL_CODE"))
    }

    @Test
    fun adminGateAllowsOnlyConfiguredAdminEmail() {
        assertFalse(AdminGate.isAdmin(null, ""))
        assertFalse(AdminGate.isAdmin("", ""))
        assertFalse(AdminGate.isAdmin("guest@example.com", ""))
        assertFalse(AdminGate.isAdmin("guest@example.com", "omkarpatel082010@gmail.com"))
        assertTrue(AdminGate.isAdmin("omkarpatel082010@gmail.com", "omkarpatel082010@gmail.com"))
        assertTrue(AdminGate.isAdmin("OmkarPatel082010@gmail.com", "omkarpatel082010@gmail.com"))
    }

    @Test
    fun pyqValidationRejectsThreeOptionsAndInvalidAnswerIndex() {
        val threeOpts = PyqBankLogic.validateCustomQuestion(
            subject = "Physics",
            chapter = "Electrostatics",
            q = "Find electric field.",
            opts = listOf("A", "B", "C"),
            ans = 0,
            solution = "E = kq/r^2",
            trap = "Sign"
        )
        assertNotNull(threeOpts)

        val badAns = PyqBankLogic.validateCustomQuestion(
            subject = "Physics",
            chapter = "Electrostatics",
            q = "Find electric field.",
            opts = listOf("A", "B", "C", "D"),
            ans = 4,
            solution = "E = kq/r^2",
            trap = "Sign"
        )
        assertNotNull(badAns)

        val valid = PyqBankLogic.validateCustomQuestion(
            subject = "Physics",
            chapter = "Electrostatics",
            q = "Find electric field.",
            opts = listOf("A", "B", "C", "D"),
            ans = 2,
            solution = "E = kq/r^2",
            trap = "Sign"
        )
        assertNull(valid)
    }

    @Test
    fun customAndBundledMergeHasNoDuplicateIds() {
        val b1 = PyqQuestion("q-1", "Physics", "Kinematics", "JEE Main", "easy", "Q1", listOf("1", "2", "3", "4"), 0, "S1", "T1", emptyList(), "original")
        val b2 = PyqQuestion("q-2", "Maths", "Sets", "JEE Main", "medium", "Q2", listOf("1", "2", "3", "4"), 1, "S2", "T2", emptyList(), "original")
        val c1 = b1.copy(q = "Q1 updated", source = "custom")
        val c3 = PyqQuestion("custom-3", "Chemistry", "Mole Concept", "JEE Main", "easy", "Q3", listOf("1", "2", "3", "4"), 3, "S3", "T3", emptyList(), "custom")

        val merged = PyqBankLogic.mergeBundledAndCustom(listOf(b1, b2), listOf(c1, c3))
        assertEquals(3, merged.size)
        assertEquals(3, merged.map { it.id }.distinct().size)
        assertEquals("Q1 updated", merged.first { it.id == "q-1" }.q)
        assertEquals("custom", merged.first { it.id == "custom-3" }.source)
    }

    @Test
    fun sha1FormatterProducesTwentyColonSeparatedUppercaseHexPairs() {
        val sampleDigest = ByteArray(20) { index -> (index * 13 + 5).toByte() }
        val formatted = SigningSha1Helper.formatSha1Hex(sampleDigest)
        assertTrue(Regex("^[0-9A-F]{2}(:[0-9A-F]{2}){19}$").matches(formatted))

        val certFormatted = SigningSha1Helper.sha1FingerprintFromCertBytes("test-cert-bytes".toByteArray())
        assertTrue(Regex("^[0-9A-F]{2}(:[0-9A-F]{2}){19}$").matches(certFormatted))
        assertEquals(59, certFormatted.length)
    }
}
