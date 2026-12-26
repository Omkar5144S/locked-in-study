package app.omkar.lockedin.nativeui.ink

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import org.robolectric.RuntimeEnvironment
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class OcrHelperTest {

    @Test
    fun sanitizeRecognizedText_trimsAndDropsBlank() {
        assertNull(OcrHelper.sanitizeRecognizedText(null))
        assertNull(OcrHelper.sanitizeRecognizedText("   \n\t  "))
        assertEquals("F = ma", OcrHelper.sanitizeRecognizedText("  F = ma \n"))
    }

    @Test
    fun recognizeTextFromUri_handlesTestImageWithoutCrashing(): Unit = runBlocking {
        // Play Services ML Kit OCR engine is unavailable under Robolectric JVM; verify safe fallback.
        val ctx: Context = RuntimeEnvironment.getApplication()
        val bmp = Bitmap.createBitmap(240, 80, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        val paint = Paint().apply {
            color = Color.BLACK
            textSize = 28f
        }
        canvas.drawText("HELLO", 20f, 52f, paint)
        val imgFile = File(ctx.cacheDir, "ocr_test.png")
        imgFile.outputStream().use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        bmp.recycle()

        val result = OcrHelper.recognizeTextFromUri(ctx, Uri.fromFile(imgFile))
        // Either null (no GMS in Robolectric) or trimmed non-empty text
        if (result != null) {
            assertEquals(result.trim(), result)
        }
        imgFile.delete()
        Unit
    }
}
