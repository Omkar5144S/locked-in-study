package app.omkar.lockedin.reliability

import app.omkar.lockedin.data.db.DbCorruptionRecovery
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Milestone D10: header detection is pure file IO, testable off-device. */
class DbCorruptionFileLogicTest {

    @Test
    fun detectsGarbageHeaderAndAcceptsSqliteHeader() {
        val file = File.createTempFile("d10_header", ".sqlite")
        try {
            assertFalse("empty file is a valid fresh DB", DbCorruptionRecovery.isCorruptFile(file))

            file.writeText("SQLite format 3\u0000" + "payload")
            assertFalse(DbCorruptionRecovery.isCorruptFile(file))

            file.writeBytes(ByteArray(1024) { 0x5A })
            assertTrue(DbCorruptionRecovery.isCorruptFile(file))

            file.writeBytes(ByteArray(8) { 0x00 })
            assertTrue("short header is corrupt", DbCorruptionRecovery.isCorruptFile(file))
        } finally {
            file.delete()
        }
    }

    @Test
    fun missingFileIsNotCorrupt() {
        assertFalse(DbCorruptionRecovery.isCorruptFile(File("/definitely/not/here.db")))
    }
}
