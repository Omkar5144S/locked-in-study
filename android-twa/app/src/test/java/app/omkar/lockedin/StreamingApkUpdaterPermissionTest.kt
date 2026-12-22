package app.omkar.lockedin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

class StreamingApkUpdaterPermissionTest {

    @Test
    fun resolvesPerOemManufacturersAccurately() {
        assertEquals(StreamingApkUpdater.OemType.IQOO, StreamingApkUpdater.resolveOemType("vivo", "iQOO"))
        assertEquals(StreamingApkUpdater.OemType.VIVO, StreamingApkUpdater.resolveOemType("vivo", "vivo"))
        assertEquals(StreamingApkUpdater.OemType.MIUI, StreamingApkUpdater.resolveOemType("Xiaomi", "Redmi"))
        assertEquals(StreamingApkUpdater.OemType.MIUI, StreamingApkUpdater.resolveOemType("Xiaomi", "POCO"))
        assertEquals(StreamingApkUpdater.OemType.STOCK, StreamingApkUpdater.resolveOemType("Google", "google"))
    }

    @Test
    fun detectsSignatureMismatchErrors() {
        assertTrue(StreamingApkUpdater.isSignatureMismatchError("INSTALL_FAILED_UPDATE_INCOMPATIBLE: signatures do not match"))
        assertTrue(StreamingApkUpdater.isSignatureMismatchError("Failure: signature mismatch"))
        assertTrue(StreamingApkUpdater.isSignatureMismatchError("INSTALL_PARSE_FAILED_INCONSISTENT_CERTIFICATES"))
        assertFalse(StreamingApkUpdater.isSignatureMismatchError("Download failed with HTTP 404"))
    }

    @Test
    fun defaultCallbacksForwardToErrorSafely() {
        val lastError = AtomicReference("")
        val cb = object : StreamingApkUpdater.DownloadCallback {
            override fun onProgress(percent: Int, status: String) = Unit
            override fun onError(message: String) {
                lastError.set(message)
            }
        }
        cb.onPermissionRequired()
        assertTrue(lastError.get().contains("Install unknown apps"))

        cb.onSignatureMismatch("https://github.com/Omkar5144S/locked-in-study/releases/latest")
        assertTrue(lastError.get().contains("GitHub"))
    }

    @Test
    fun customPermissionCallbackDoesNotTriggerGenericError() {
        val permCalled = AtomicBoolean(false)
        val errCalled = AtomicBoolean(false)
        val cb = object : StreamingApkUpdater.DownloadCallback {
            override fun onProgress(percent: Int, status: String) = Unit
            override fun onError(message: String) { errCalled.set(true) }
            override fun onPermissionRequired() { permCalled.set(true) }
        }
        cb.onPermissionRequired()
        assertTrue(permCalled.get())
        assertFalse(errCalled.get())
    }
}
