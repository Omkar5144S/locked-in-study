package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ImageOrphanCleanupOnInitTest {

    @Test
    fun sweepPendingDeletes_removesOrphanAndKeepsLiveBlock() {
        val filesDir = Files.createTempDirectory("orphan_init_test").toFile()
        try {
            val imagesDir = File(filesDir, "images").apply { mkdirs() }
            val orphanFile = File(imagesDir, "blk_orphan.webp").apply { writeText("img1") }
            val liveFile = File(imagesDir, "blk_live.webp").apply { writeText("img2") }

            ImageOrphanCleanup.markPendingDelete(filesDir, "blk_orphan")
            ImageOrphanCleanup.markPendingDelete(filesDir, "blk_live")

            val swept = ImageOrphanCleanup.sweepPendingDeletes(filesDir, liveBlockIds = setOf("blk_live"))

            assertEquals(1, swept)
            assertFalse("Orphan webp must be deleted", orphanFile.exists())
            assertFalse("Orphan marker must be removed", ImageOrphanCleanup.isPendingDelete(filesDir, "blk_orphan"))
            assertTrue("Live webp must remain", liveFile.exists())
            assertTrue("Live marker stays until block is gone", ImageOrphanCleanup.isPendingDelete(filesDir, "blk_live"))
        } finally {
            filesDir.deleteRecursively()
        }
    }
}
