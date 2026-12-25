package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccentChoicesTest {
    @Test
    fun defaultsUseActivePaletteWithoutHardcodedIndigo() {
        val primary = 0xFFE86A33L
        val bright = 0xFFFF9A62L
        val dim = 0xFF8C3B18L
        val choices = AccentChoices.defaultsFromPalette(primary, bright, dim)
        assertTrue(choices.contains(primary))
        assertTrue(choices.contains(bright))
        assertTrue(choices.contains(dim))
        assertFalse("Hardcoded Indigo 0xFF6366F1L must not be in default palette choices", choices.contains(0xFF6366F1L))
    }
}
