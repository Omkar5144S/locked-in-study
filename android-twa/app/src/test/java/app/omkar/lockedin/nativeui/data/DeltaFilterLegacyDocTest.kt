package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeltaFilterLegacyDocTest {

    @Test
    fun legacySchemaForcesFullPullEvenWhenCursorPositive() {
        val effective = FirestoreDeltaFilter.effectiveCursorMs(
            storedCursorMs = 5_000L,
            storedSchemaVersion = 0,
            forceFull = false
        )
        assertEquals(0L, effective)

        // Doc with absent updatedAtMs (mapped to 0L) is NOT skipped once cursor is 0L.
        val legacyDoc = FirestoreDocCodec.mapToRecord("legacy-1", mapOf("title" to "Old Note"))
        assertEquals(0L, legacyDoc.updatedAtMs)
        assertTrue(FirestoreDeltaFilter.shouldDownload(legacyDoc.updatedAtMs, effective))
    }

    @Test
    fun confirmedSchemaUsesDeltaCursor() {
        val effective = FirestoreDeltaFilter.effectiveCursorMs(
            storedCursorMs = 5_000L,
            storedSchemaVersion = FirestoreDeltaFilter.SCHEMA_VERSION_UPDATED_AT,
            forceFull = false
        )
        assertEquals(5_000L, effective)
        assertFalse(FirestoreDeltaFilter.shouldDownload(docUpdatedAtMs = 4_999L, lastSyncedAtMs = effective))
        assertTrue(FirestoreDeltaFilter.shouldDownload(docUpdatedAtMs = 5_001L, lastSyncedAtMs = effective))
    }

    @Test
    fun forceFullOverridesConfirmedSchemaCursor() {
        assertEquals(
            0L,
            FirestoreDeltaFilter.effectiveCursorMs(
                storedCursorMs = 5_000L,
                storedSchemaVersion = FirestoreDeltaFilter.SCHEMA_VERSION_UPDATED_AT,
                forceFull = true
            )
        )
    }

    @Test
    fun detectsMissingOrZeroUpdatedAtMsAndPreventsSchemaPromotion() {
        val mixedDocs: List<Pair<String, Map<String, Any?>>> = listOf(
            "d1" to mapOf("updatedAtMs" to 1_234L),
            "d2" to mapOf("title" to "No timestamp")
        )
        assertTrue(FirestoreDeltaFilter.hasMissingUpdatedAtMs(mixedDocs))
        assertEquals(0, FirestoreDeltaFilter.nextSchemaVersion(allDocsHaveUpdatedAtMs = false))

        val zeroDocs: List<Pair<String, Map<String, Any?>>> = listOf(
            "d3" to mapOf("updatedAtMs" to 0L)
        )
        assertTrue(FirestoreDeltaFilter.hasMissingUpdatedAtMs(zeroDocs))

        val cleanDocs: List<Pair<String, Map<String, Any?>>> = listOf(
            "d4" to mapOf("updatedAtMs" to 1_234L),
            "d5" to mapOf("updatedAtMs" to 5_678L)
        )
        assertFalse(FirestoreDeltaFilter.hasMissingUpdatedAtMs(cleanDocs))
        assertEquals(
            FirestoreDeltaFilter.SCHEMA_VERSION_UPDATED_AT,
            FirestoreDeltaFilter.nextSchemaVersion(allDocsHaveUpdatedAtMs = true)
        )
    }

    @Test
    fun schemaVersionKeyIsNamespaced() {
        assertEquals(
            "col_schema_version_sessions",
            FirestoreDeltaFilter.collectionSchemaVersionKey("sessions")
        )
    }
}
