package app.omkar.lockedin.nativeui.ink

import java.io.File

/**
 * v3.4.1.3 G1: Deferred image file cleanup for deleted [ExtraBlock.ImageBlock]s.
 * Deleting a block writes a marker under `filesDir/images/.onDelete/<blockId>` so undo
 * can cancel the deletion without touching the `.webp` file. On note close/reopen,
 * [sweepPendingDeletes] deletes every marked `<blockId>.webp` and removes its marker.
 */
object ImageOrphanCleanup {
    private const val IMAGES_DIR = "images"
    private const val MARKER_DIR = ".onDelete"

    private fun imagesDir(filesDir: File): File = File(filesDir, IMAGES_DIR)
    private fun markerDir(filesDir: File): File = File(imagesDir(filesDir), MARKER_DIR)
    private fun markerFile(filesDir: File, blockId: String): File = File(markerDir(filesDir), blockId)
    private fun imageFile(filesDir: File, blockId: String): File = File(imagesDir(filesDir), "$blockId.webp")

    fun markPendingDelete(filesDir: File, blockId: String) {
        if (blockId.isBlank()) return
        val dir = markerDir(filesDir)
        if (!dir.exists()) dir.mkdirs()
        val marker = markerFile(filesDir, blockId)
        if (!marker.exists()) {
            runCatching { marker.createNewFile() }
        }
    }

    fun cancelPendingDelete(filesDir: File, blockId: String): Boolean {
        if (blockId.isBlank()) return false
        val marker = markerFile(filesDir, blockId)
        return marker.exists() && marker.delete()
    }

    fun isPendingDelete(filesDir: File, blockId: String): Boolean {
        if (blockId.isBlank()) return false
        return markerFile(filesDir, blockId).exists()
    }

    fun sweepPendingDeletes(filesDir: File): Int =
        sweepPendingDeletes(filesDir, emptySet())

    /**
     * Sweeps markers whose [blockId] is not in [liveBlockIds]. This closes the crash-window gap
     * on ViewModel init without deleting images that are still referenced by loaded note pages.
     */
    fun sweepPendingDeletes(filesDir: File, liveBlockIds: Set<String>): Int {
        val dir = markerDir(filesDir)
        val markers = dir.listFiles() ?: return 0
        var deletedCount = 0
        for (marker in markers) {
            if (!marker.isFile) continue
            val blockId = marker.name
            if (blockId in liveBlockIds) continue
            val webp = imageFile(filesDir, blockId)
            if (webp.exists() && webp.delete()) {
                deletedCount++
            }
            marker.delete()
        }
        return deletedCount
    }
}
