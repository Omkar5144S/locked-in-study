package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ImageOrphanCleanupTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun deleteThenSweep_removesWebpAndMarker() {
        val filesDir = tmp.newFolder("files")
        val imagesDir = File(filesDir, "images").apply { mkdirs() }
        val webp = File(imagesDir, "img-1.webp").apply { writeBytes(byteArrayOf(1, 2, 3)) }

        ImageOrphanCleanup.markPendingDelete(filesDir, "img-1")
        assertTrue(webp.exists())
        assertTrue(ImageOrphanCleanup.isPendingDelete(filesDir, "img-1"))

        val swept = ImageOrphanCleanup.sweepPendingDeletes(filesDir)
        assertEquals(1, swept)
        assertFalse(webp.exists())
        assertFalse(ImageOrphanCleanup.isPendingDelete(filesDir, "img-1"))
    }

    @Test
    fun deleteThenUndoThenSweep_preservesWebp() {
        val filesDir = tmp.newFolder("files2")
        val imagesDir = File(filesDir, "images").apply { mkdirs() }
        val webp = File(imagesDir, "img-2.webp").apply { writeBytes(byteArrayOf(4, 5, 6)) }

        ImageOrphanCleanup.markPendingDelete(filesDir, "img-2")
        assertTrue(ImageOrphanCleanup.cancelPendingDelete(filesDir, "img-2"))

        val swept = ImageOrphanCleanup.sweepPendingDeletes(filesDir)
        assertEquals(0, swept)
        assertTrue(webp.exists())
        assertFalse(ImageOrphanCleanup.isPendingDelete(filesDir, "img-2"))
    }

    @Test
    fun sweepIgnoresUnmarkedImages() {
        val filesDir = tmp.newFolder("files3")
        val imagesDir = File(filesDir, "images").apply { mkdirs() }
        val keep = File(imagesDir, "keep.webp").apply { writeBytes(byteArrayOf(7)) }
        val drop = File(imagesDir, "drop.webp").apply { writeBytes(byteArrayOf(8)) }

        ImageOrphanCleanup.markPendingDelete(filesDir, "drop")
        val swept = ImageOrphanCleanup.sweepPendingDeletes(filesDir)

        assertEquals(1, swept)
        assertTrue(keep.exists())
        assertFalse(drop.exists())
    }
}
