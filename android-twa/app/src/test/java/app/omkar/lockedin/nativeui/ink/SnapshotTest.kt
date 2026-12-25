package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class SnapshotTest {

    @Test
    fun snapshot_keepsLast5_skipsDuplicate_andRestoresWithUndoCommand() {
        NoteVersionSnapshotStore.clearCache()
        val filesDir = Files.createTempDirectory("snapshot_test").toFile()
        try {
            val pageId = "page_1"
            // Duplicate content hash should be skipped
            val first = NoteVersionSnapshotStore.snapshot(filesDir, pageId, """{"content":"v1"}""", timestampMs = 1000L)
            val dup = NoteVersionSnapshotStore.snapshot(filesDir, pageId, """{"content":"v1"}""", timestampMs = 1400L)
            assertNotNull(first)
            assertNull(dup)

            // 5 more distinct edits => total 6 distinct, keep last 5
            for (i in 2..6) {
                NoteVersionSnapshotStore.snapshot(
                    filesDir,
                    pageId,
                    """{"content":"v$i"}""",
                    timestampMs = 1000L + i * 500L
                )
            }

            val snaps = NoteVersionSnapshotStore.getSnapshots(filesDir, pageId)
            assertEquals(5, snaps.size)
            assertEquals("v6", snaps.first().previewText)
            assertEquals("v2", snaps.last().previewText)

            // Restore snapshot 3 (v4)
            val targetTs = snaps[2].timestampMs
            val restored = NoteVersionSnapshotStore.restoreSnapshot(filesDir, pageId, targetTs)
            assertTrue(restored!!.contains("\"v4\""))

            // Restoring pushes one undoable RestoreSnapshotCommand
            val stack = NoteCommandStack()
            val oldState = NoteCommandState(emptyList(), listOf(ExtraBlock.TextBlock(id = "b", content = "v6")))
            val newState = NoteCommandState(emptyList(), listOf(ExtraBlock.TextBlock(id = "b", content = "v4")))
            val cmd = NoteCommand.RestoreSnapshotCommand(oldState, newState)
            var cur = cmd.apply(oldState)
            stack.push(cmd)
            assertEquals("v4", (cur.blocks.single() as ExtraBlock.TextBlock).content)

            cur = stack.undo()!!.reverse(cur)
            assertEquals("v6", (cur.blocks.single() as ExtraBlock.TextBlock).content)
        } finally {
            filesDir.deleteRecursively()
            NoteVersionSnapshotStore.clearCache()
        }
    }
}
