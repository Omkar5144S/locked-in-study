package app.omkar.lockedin

import app.omkar.lockedin.nativeui.ui.rooms.FirebaseRoomsRepository
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RoomMemberUidsTest {

    @Test
    fun joinBuildsAppendMissingElementsCommitTransform() {
        val raw = FirebaseRoomsRepository.buildMemberUidsCommitBody(
            roomId = "JEE-2026",
            uid = "user-abc",
            add = true
        )
        val json = JSONObject(raw)
        val transform = json.getJSONArray("writes").getJSONObject(0).getJSONObject("transform")
        assertTrue(transform.getString("document").endsWith("/rooms/JEE-2026"))
        val fieldTransform = transform.getJSONArray("fieldTransforms").getJSONObject(0)
        assertEquals("memberUids", fieldTransform.getString("fieldPath"))
        val values = fieldTransform.getJSONObject("appendMissingElements").getJSONArray("values")
        assertEquals("user-abc", values.getJSONObject(0).getString("stringValue"))
    }

    @Test
    fun leaveBuildsRemoveAllFromArrayCommitTransform() {
        val raw = FirebaseRoomsRepository.buildMemberUidsCommitBody(
            roomId = "JEE-2026",
            uid = "user-abc",
            add = false
        )
        val json = JSONObject(raw)
        val transform = json.getJSONArray("writes").getJSONObject(0).getJSONObject("transform")
        val fieldTransform = transform.getJSONArray("fieldTransforms").getJSONObject(0)
        assertEquals("memberUids", fieldTransform.getString("fieldPath"))
        val values = fieldTransform.getJSONObject("removeAllFromArray").getJSONArray("values")
        assertEquals("user-abc", values.getJSONObject(0).getString("stringValue"))
    }

    @Test
    fun memberUidsFastPathMatchesFirestoreRules() {
        assertTrue(FirebaseRoomsRepository.canHitMemberUidsFastPath(listOf("host-1", "user-abc"), "user-abc"))
        assertFalse(FirebaseRoomsRepository.canHitMemberUidsFastPath(listOf("host-1"), "user-xyz"))
        assertFalse(FirebaseRoomsRepository.canHitMemberUidsFastPath(emptyList(), ""))

        val rulesFile = listOf(
            File("../firestore.rules"),
            File("firestore.rules")
        ).firstOrNull { it.exists() }
        if (rulesFile != null) {
            val rulesText = rulesFile.readText()
            assertTrue(
                "firestore.rules must keep memberUids fast path in isRoomMemberFast",
                rulesText.contains("request.auth.uid in get(roomPath).data.memberUids")
            )
        }
    }
}
