package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.ChapterAliasEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChapterNormalizerTest {
    @Test fun normalizesTrimmedCaseInsensitiveAliases() {
        ChapterNormalizer.replaceAliases(listOf(ChapterAliasEntity("Physics", "Kinematics", "kinematics")))
        assertEquals("kinematics", ChapterNormalizer.normalize(" physics ", " kinematics "))
    }

    @Test fun unknownAliasReturnsNull() {
        ChapterNormalizer.replaceAliases(emptyList())
        assertNull(ChapterNormalizer.normalize("Physics", "Unknown"))
    }
}
