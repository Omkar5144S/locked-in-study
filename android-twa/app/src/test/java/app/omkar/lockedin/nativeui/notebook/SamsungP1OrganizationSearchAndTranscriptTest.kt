package app.omkar.lockedin.nativeui.notebook

import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ink.NoteSearchIndex
import app.omkar.lockedin.nativeui.ui.notebook.AudioTranscriptPolicy
import app.omkar.lockedin.nativeui.ui.notebook.CategoryTreeClosure
import app.omkar.lockedin.nativeui.ui.notebook.CoverTemplate
import app.omkar.lockedin.nativeui.ui.notebook.NoteCoverEngine
import app.omkar.lockedin.nativeui.ui.notebook.TagFilterLogic
import app.omkar.lockedin.nativeui.ui.notebook.TranscriptSegment
import app.omkar.lockedin.nativeui.ui.notebook.TrashLifecycle
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SamsungP1OrganizationSearchAndTranscriptTest {

    // ── G1: Closure-table folder hierarchy ────────────────────────────────────

    @Test
    fun closureTableSupportsDeepNestingMoveCycleGuardAndBreadcrumbs() {
        val tree = CategoryTreeClosure()
        val f1 = tree.createFolder("JEE")
        val f2 = tree.createFolder("Physics", parentId = f1.id)
        val f3 = tree.createFolder("Mechanics", parentId = f2.id)
        val f4 = tree.createFolder("Rotational", parentId = f3.id)
        val f5 = tree.createFolder("Torque", parentId = f4.id)

        // Unlimited depth (depth 4 verified, no arbitrary cap)
        assertEquals(4, tree.depthOf(f5.id))
        assertEquals(listOf("JEE", "Physics", "Mechanics", "Rotational", "Torque"), tree.breadcrumbsFor(f5.id).map { it.name })
        assertTrue(tree.descendantsOf(f1.id).containsAll(setOf(f2.id, f3.id, f4.id, f5.id)))

        // Cycle prevention: moving ancestor into own descendant MUST fail
        assertFalse(tree.moveFolder(f2.id, f5.id))
        assertFalse(tree.moveFolder(f2.id, f2.id))

        // Valid move reparents subtree cleanly
        val other = tree.createFolder("Archive")
        assertTrue(tree.moveFolder(f4.id, other.id))
        assertEquals(listOf("Archive", "Rotational", "Torque"), tree.breadcrumbsFor(f5.id).map { it.name })
        assertFalse(tree.descendantsOf(f2.id).contains(f5.id))

        // Rename & subtree delete
        assertTrue(tree.renameFolder(other.id, "Revision"))
        assertEquals("Revision", tree.getFolder(other.id)?.name)
        val removed = tree.deleteFolderSubtree(other.id)
        assertEquals(setOf(other.id, f4.id, f5.id), removed)
    }

    // ── G1: Unlimited multi-tag filtering ─────────────────────────────────────

    @Test
    fun tagFilterSupportsUnlimitedTagsAndSearch() {
        val manyTags = (1..25).map { "tag$it" }
        val d1 = NoteDeck(id = "d1", folderName = "Physics", title = "Optics", tags = manyTags + "PYQ")
        val d2 = NoteDeck(id = "d2", folderName = "Chem", title = "Organic", tags = listOf("important", "pyq"))
        val decks = listOf(d1, d2)

        assertEquals(27, TagFilterLogic.collectAllTags(decks).size)
        assertEquals(2, TagFilterLogic.filterDecksByTags(decks, setOf("#PYQ"), matchAll = false).size)
        assertEquals(1, TagFilterLogic.filterDecksByTags(decks, setOf("pyq", "tag25"), matchAll = true).size)
        assertEquals(listOf("important"), TagFilterLogic.searchTags(TagFilterLogic.collectAllTags(decks), "imp"))
    }

    // ── G1: Trash soft-delete & 30-day auto-purge timing ──────────────────────

    @Test
    fun trashAutoPurgeEnforces30DayRetention() {
        val dayMs = 24L * 60L * 60L * 1000L
        val now = 1_700_000_000_000L
        val deck = NoteDeck(id = "td1", folderName = "Physics", title = "Draft")
        val trashed = TrashLifecycle.softDelete(deck, nowMs = now - 29L * dayMs)
        assertTrue(trashed.isTrashed)
        assertFalse(TrashLifecycle.isExpired(trashed, now))
        assertEquals(1, TrashLifecycle.daysRemaining(trashed, now))

        val expired = TrashLifecycle.softDelete(deck, nowMs = now - 30L * dayMs)
        assertTrue(TrashLifecycle.isExpired(expired, now))
        assertEquals(0, TrashLifecycle.daysRemaining(expired, now))

        val restored = TrashLifecycle.restore(expired)
        assertFalse(restored.isTrashed)
        assertEquals(0L, restored.trashedAtMs)
    }

    // ── G2: Offline Note Covers (zero AI, zero 100-char minimum) ──────────────

    @Test
    fun offlineCoverWorksWithZeroCharsAndSuppressesLockedPreview() {
        val blankDeck = NoteDeck(id = "c1", folderName = "Maths", title = "Quick Sketch")
        val spec = NoteCoverEngine.buildCoverSpec(blankDeck)
        assertEquals("Quick Sketch", spec.title)
        assertEquals("", spec.previewText)
        assertEquals(CoverTemplate.GRADIENT, spec.template)

        val lockedDeck = NoteDeck(
            id = "c2",
            folderName = "Maths",
            title = "Secret Diary",
            isLocked = true,
            pages = listOf(NotePage(extraBlocks = listOf(ExtraBlock.TextBlock(content = "TOP_SECRET_TOKEN"))))
        )
        val lockedSpec = NoteCoverEngine.buildCoverSpec(lockedDeck)
        assertEquals("Locked note", lockedSpec.title)
        assertEquals("", lockedSpec.previewText)
        assertTrue(lockedSpec.isLocked)
    }

    // ── G3: Per-page search index & pre-match locked-note exclusion ───────────

    @Test
    fun searchIndexTracksVersionPageNumbersAndExcludesLockedPlaintextPreMatch() {
        NoteSearchIndex.clear()
        val v0 = NoteSearchIndex.currentIndexVersion()

        val unlocked = NoteDeck(
            id = "u1",
            folderName = "Physics",
            title = "Electrostatics",
            tags = listOf("gauss"),
            pages = listOf(
                NotePage(pageId = "p1", recognizedText = "Coulomb law vector form"),
                NotePage(
                    pageId = "p2",
                    pdfExtractedText = "Dielectric polarization constant",
                    transcriptSegments = listOf(TranscriptSegment(10_000L, 20_000L, "Capacitance energy density"))
                )
            )
        )
        val locked = NoteDeck(
            id = "l1",
            folderName = "Private",
            title = "Hidden Title",
            isLocked = true,
            tags = listOf("secretTag"),
            pages = listOf(
                NotePage(
                    pageId = "lp1",
                    recognizedText = "ULTRA_SECRET_HWR_VALUE",
                    pdfExtractedText = "ULTRA_SECRET_PDF_VALUE",
                    transcriptSegments = listOf(TranscriptSegment(0L, 5_000L, "ULTRA_SECRET_AUDIO"))
                )
            )
        )

        NoteSearchIndex.rebuildAll(listOf(unlocked, locked))
        assertTrue(NoteSearchIndex.currentIndexVersion() > v0)

        // Exact page jump hit
        val pdfHits = NoteSearchIndex.search("polarization")
        assertEquals(1, pdfHits.size)
        assertEquals(2, pdfHits.single().pageNumber)
        assertEquals("pdf", pdfHits.single().matchedField)

        val audioHits = NoteSearchIndex.search("capacitance")
        assertEquals(1, audioHits.size)
        assertEquals(2, audioHits.single().pageNumber)
        assertEquals("transcript", audioHits.single().matchedField)

        val hwrHits = NoteSearchIndex.search("coulomb")
        assertEquals(1, hwrHits.size)
        assertEquals(1, hwrHits.single().pageNumber)
        assertEquals("hwr", hwrHits.single().matchedField)

        // Locked note plaintext MUST NEVER match
        assertTrue(NoteSearchIndex.search("ULTRA_SECRET_HWR_VALUE").isEmpty())
        assertTrue(NoteSearchIndex.search("ULTRA_SECRET_PDF_VALUE").isEmpty())
        assertTrue(NoteSearchIndex.search("ULTRA_SECRET_AUDIO").isEmpty())
        assertTrue(NoteSearchIndex.search("Hidden Title").isEmpty())
        assertTrue(NoteSearchIndex.search("secretTag").isEmpty())

        // Locked placeholder appears with empty snippet
        val placeholderHits = NoteSearchIndex.search("locked note")
        assertEquals(1, placeholderHits.size)
        assertEquals("Locked note", placeholderHits.single().title)
        assertEquals("", placeholderHits.single().snippet)
        assertTrue(placeholderHits.single().isLocked)

        // Delete removes stale hits & bumps version
        val vBeforeDel = NoteSearchIndex.currentIndexVersion()
        NoteSearchIndex.removeDeck("u1")
        assertTrue(NoteSearchIndex.currentIndexVersion() > vBeforeDel)
        assertTrue(NoteSearchIndex.search("polarization").isEmpty())
        NoteSearchIndex.clear()
    }

    // ── G4: Audio Transcript Anchors (no 3h artificial cap) ───────────────────

    @Test
    fun transcriptAnchorsSeekAndAllowOver3HourRecordings() {
        val segs = listOf(
            TranscriptSegment(0L, 60_000L, "Intro"),
            TranscriptSegment(60_000L, 120_000L, "Derivation"),
            TranscriptSegment(AudioTranscriptPolicy.LONG_RECORDING_WARNING_MS + 5_000L, AudioTranscriptPolicy.LONG_RECORDING_WARNING_MS + 65_000L, "Hour 4 recap")
        )
        assertEquals(60_000L, AudioTranscriptPolicy.seekPositionForSegment(segs[1]))
        assertEquals(1, AudioTranscriptPolicy.findActiveSegmentIndex(segs, 90_000L))

        val over3h = AudioTranscriptPolicy.LONG_RECORDING_WARNING_MS + 600_000L
        assertTrue(AudioTranscriptPolicy.shouldWarnLongRecording(over3h))
        assertTrue(AudioTranscriptPolicy.canContinueRecording(over3h))
        assertEquals("03:10:00", AudioTranscriptPolicy.formatTimestamp(over3h))

        val many = (0 until 120).map { i -> TranscriptSegment(i * 1000L, (i + 1) * 1000L, "Line $i") }
        assertEquals(3, AudioTranscriptPolicy.chunkCount(many.size))
        assertEquals(50, AudioTranscriptPolicy.paginateSegments(many, 0).size)
        assertEquals(20, AudioTranscriptPolicy.paginateSegments(many, 2).size)
    }

    // ── G5: Sensei AI wiring invariant ────────────────────────────────────────

    @Test
    fun senseiLocalAiAccessibleFromSettingsAndStudioPill() {
        val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val settingsSrc = File(root, "app/omkar/lockedin/nativeui/ui/settings/SettingsHub.kt").readText()
        assertTrue(settingsSrc.contains("\"Sensei Local AI\""))
        assertTrue(settingsSrc.contains("SenseiModelSettingsDialog"))

        val notebookSrc = File(root, "app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt").readText()
        assertTrue(notebookSrc.contains("\"Sensei AI\""))
        assertTrue(notebookSrc.contains("SenseiModelSettingsDialog"))
    }
}
