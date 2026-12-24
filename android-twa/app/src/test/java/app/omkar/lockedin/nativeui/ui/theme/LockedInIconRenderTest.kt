package app.omkar.lockedin.nativeui.ui.theme

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LockedInIconRenderTest {

    @Test
    fun everyIconKeyResolvesToNonNullVector() {
        assertTrue(IconKey.entries.size >= 20)
        IconKey.entries.forEach { key ->
            val vector = key.toImageVector()
            assertNotNull("IconKey.$key resolved to null", vector)
            assertTrue("IconKey.$key name blank", vector.name.isNotBlank())
        }
    }
}
