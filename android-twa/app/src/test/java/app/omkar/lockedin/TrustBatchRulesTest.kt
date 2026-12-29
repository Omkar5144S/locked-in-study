package app.omkar.lockedin

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TrustBatchRulesTest {
    private fun loadRepoFile(relPath: String): File {
        val candidates = listOf(
            File("../$relPath"),
            File(relPath),
            File("../../$relPath")
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun feedbackHelperAndMatchBlockEnforceStrictContract() {
        val rules = loadRepoFile("firestore.rules").readText()
        assertTrue(rules.contains("function isValidFeedback(data)"))
        assertTrue(rules.contains("'uid', 'rating', 'comment', 'createdAtMs'"))
        assertTrue(rules.contains("'appVersion', 'platform', 'createdAt'"))
        assertTrue(rules.contains("data.uid is string && data.uid == request.auth.uid"))
        assertTrue(rules.contains("data.rating is number && data.rating >= 1 && data.rating <= 5"))
        assertTrue(rules.contains("data.comment is string && data.comment.size() <= 300"))
        assertTrue(rules.contains("data.createdAtMs is number && data.createdAtMs > 0"))
        assertTrue(rules.contains("data.createdAt is timestamp"))

        val feedbackIdx = rules.indexOf("match /feedback/{docId}")
        assertTrue("match /feedback/{docId} missing", feedbackIdx > 0)
        val feedbackBlock = rules.substring(feedbackIdx)
        assertTrue(feedbackBlock.contains("allow read: if isAdmin() ||"))
        assertTrue(feedbackBlock.contains("(isAuthenticated() && resource.data.uid == request.auth.uid);"))
        assertTrue(feedbackBlock.contains("allow create: if isAuthenticated() && isValidFeedback(request.resource.data);"))
        assertTrue(feedbackBlock.contains("allow update, delete: if false;"))
    }

    @Test
    fun roomsUpdateRuleIncludesMemberTimerOnlyBranchAndPreservesHostBranch() {
        val rules = loadRepoFile("firestore.rules").readText()
        val roomsStart = rules.indexOf("match /rooms/{roomId}")
        val participantsStart = rules.indexOf("match /participants/{participantId}", roomsStart)
        val block = rules.substring(roomsStart, participantsStart)
        assertTrue(block.contains("areImmutableFieldsUnchanged(['createdAt', 'hostUid', 'hostId'])"))
        assertTrue(block.contains("isRoomHost(resource.data)"))
        assertTrue(block.contains("isAdmin()"))
        assertTrue(block.contains("isRoomMember(roomId)"))
        assertTrue(block.contains("request.resource.data.diff(resource.data).affectedKeys().hasOnly(['timerState', 'updatedAt'])"))
    }

    @Test
    fun sizeReductionHelpersExistAndAreReused() {
        val rules = loadRepoFile("firestore.rules").readText()
        assertTrue(rules.contains("function isBoundedString(val, maxLen)"))
        assertTrue(rules.contains("function isNonEmptyString(val, maxLen)"))
        assertTrue(rules.contains("function isBoundedNumber(val, minVal, maxVal)"))
        assertTrue(rules.contains("function isTime(val)"))
        assertTrue(rules.contains("function isAuthOwner(uid)"))

        fun callCount(name: String): Int =
            Regex("""\b$name\(""").findAll(rules).count() - 1 // exclude definition

        assertTrue("isBoundedString calls too low", callCount("isBoundedString") >= 50)
        assertTrue("isNonEmptyString calls too low", callCount("isNonEmptyString") >= 45)
        assertTrue("isBoundedNumber calls too low", callCount("isBoundedNumber") >= 35)
        assertTrue("isTime calls too low", callCount("isTime") >= 25)
        assertTrue("isAuthOwner calls too low", callCount("isAuthOwner") >= 10)
    }

    @Test
    fun userFacingStringsContainNoDriveCopy() {
        val enStrings = loadRepoFile("android-twa/app/src/main/res/values/strings.xml").readText()
        val hiStrings = loadRepoFile("android-twa/app/src/main/res/values-hi/strings.xml").readText()
        val stringValRegex = Regex("""<string[^>]*>([^<]*)</string>""")
        for ((label, xml) in listOf("values/strings.xml" to enStrings, "values-hi/strings.xml" to hiStrings)) {
            val hits = stringValRegex.findAll(xml)
                .map { it.groupValues[1] }
                .filter { it.contains("Drive", ignoreCase = true) }
                .toList()
            assertTrue("$label still contains user-facing 'Drive': $hits", hits.isEmpty())
        }

        val cloudDialog = loadRepoFile(
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/settings/CloudSyncDialog.kt"
        ).readText()
        assertFalse(cloudDialog.contains("\"Backup to Drive"))
        assertFalse(cloudDialog.contains("\"Drive auth failed"))
    }
}
