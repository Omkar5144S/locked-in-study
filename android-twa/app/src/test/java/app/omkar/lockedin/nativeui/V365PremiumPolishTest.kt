package app.omkar.lockedin.nativeui

import app.omkar.lockedin.nativeui.ink.BlockLassoEngine
import app.omkar.lockedin.nativeui.ink.CanvasPageSchema
import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ink.MultiLangOcrEngine
import app.omkar.lockedin.nativeui.ink.NoteSearchFilters
import app.omkar.lockedin.nativeui.ink.NoteSearchIndex
import app.omkar.lockedin.nativeui.ink.OcrLanguage
import app.omkar.lockedin.nativeui.ink.TesseractOcrBridge
import app.omkar.lockedin.nativeui.security.AutoLockTimeout
import app.omkar.lockedin.nativeui.security.NoteLockCrypto
import app.omkar.lockedin.nativeui.security.NoteLockSessionManager
import app.omkar.lockedin.nativeui.study.StudioPresetKind
import app.omkar.lockedin.nativeui.study.StudioPresetsEngine
import app.omkar.lockedin.nativeui.ui.notebook.CategoryTreeClosure
import app.omkar.lockedin.nativeui.ui.notebook.TagFilterLogic
import app.omkar.lockedin.nativeui.ui.notebook.TrashLifecycle
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.AEADBadTagException

/**
 * v3.6.5 pure-JVM unit tests covering G1–G6:
 * - G1: AES-256-GCM note lock encryption/decryption, unique nonces, key wrapping, auto-lock timer.
 * - G2: Living Studio 6 output kinds, sourceHash staleness detection, regenerate + revert.
 * - G3: Inverted-index full-text search, `<mark>` highlighting, filters, stale/locked exclusion.
 * - G4: Closure-table folders, unlimited tags, soft-delete 30-day Trash lifecycle.
 * - G5: Multi-language OCR registry (`eng+tur+hin+ara+chi_sim+jpn+kor`), bridge & Markdown formatting.
 * - G6: Multi-page canvas schema roundtrip & block lasso select/move/scale/duplicate ops.
 */
class V365PremiumPolishTest {

    @Test
    fun aesGcmNoteBundleEncryptsAllArtifactsWithUniqueNoncesAndRejectsWrongKey() {
        val salt = NoteLockCrypto.generateSalt()
        val pass = "CorrectHorseBatteryStaple!".toCharArray()
        val key = NoteLockCrypto.deriveKey(pass, salt, NoteLockCrypto.MIN_SECURE_ITERATIONS)
        NoteLockCrypto.wipeChars(pass)

        val thumb = byteArrayOf(1, 2, 3, 4, 5)
        val audio = byteArrayOf(9, 8, 7, 6)
        val bundle = NoteLockCrypto.encryptNoteBundle(
            noteId = "note_42",
            body = "Secret thermodynamics derivation",
            snippet = "Secret thermodynamics",
            transcript = "Professor explained Carnot efficiency",
            thumbnailBytes = thumb,
            audioBytes = audio,
            key = key,
            salt = salt
        )

        val nonces = setOf(
            bundle.body.ivB64,
            bundle.snippet.ivB64,
            bundle.transcript.ivB64,
            bundle.thumbnail!!.ivB64,
            bundle.audio!!.ivB64
        )
        assertEquals(5, nonces.size)

        val decrypted = NoteLockCrypto.decryptNoteBundle("note_42", bundle, key)
        assertEquals("Secret thermodynamics derivation", decrypted.body)
        assertEquals("Secret thermodynamics", decrypted.snippet)
        assertEquals("Professor explained Carnot efficiency", decrypted.transcript)
        assertArrayEquals(thumb, decrypted.thumbnailBytes)
        assertArrayEquals(audio, decrypted.audioBytes)

        val wrongKey = NoteLockCrypto.deriveKey("WrongPassphrase!".toCharArray(), salt, NoteLockCrypto.MIN_SECURE_ITERATIONS)
        var failed = false
        try {
            NoteLockCrypto.decryptText(bundle.body, wrongKey, aad = "note_42:body")
        } catch (_: AEADBadTagException) {
            failed = true
        }
        assertTrue("Wrong passphrase must fail AES-GCM auth tag", failed)

        val wrappingKey = NoteLockCrypto.generateWrappingKeyForTest()
        val wrapped = NoteLockCrypto.wrapDerivedKey(key, wrappingKey)
        val unwrapped = NoteLockCrypto.unwrapDerivedKey(wrapped, wrappingKey)
        assertArrayEquals(key.encoded, unwrapped.encoded)

        var rejectedLow = false
        try {
            NoteLockCrypto.deriveKey("abc".toCharArray(), salt, iterations = 4_000)
        } catch (_: IllegalArgumentException) {
            rejectedLow = true
        }
        assertTrue("Must reject weak PBKDF2 iterations (<600k)", rejectedLow)
    }

    @Test
    fun autoLockSessionManagerHonorsTimeoutModes() {
        var now = 1_000L
        val mgr = NoteLockSessionManager { now }
        mgr.timeout = AutoLockTimeout.ONE_MIN
        mgr.markUnlocked("n1")
        assertTrue(mgr.isUnlocked("n1"))
        now += 59_000L
        assertTrue(mgr.isUnlocked("n1"))
        now += 2_000L
        assertFalse(mgr.isUnlocked("n1"))

        mgr.timeout = AutoLockTimeout.NEVER
        mgr.markUnlocked("n2")
        now += 99_000_000L
        assertTrue(mgr.isUnlocked("n2"))
        mgr.lock("n2")
        assertFalse(mgr.isUnlocked("n2"))
    }

    @Test
    fun livingStudioOutputsSupportAllSixKindsAndRevertPrevious() {
        val v1 = "Optics deals with reflection, refraction, and Snell law. Snell law is n1 sin theta1 equals n2 sin theta2."
        val v2 = "$v1 Total internal reflection occurs above the critical angle."

        assertEquals(6, StudioPresetKind.entries.size)
        for (kind in StudioPresetKind.entries) {
            val out1 = StudioPresetsEngine.generateOffline(kind, v1, title = "Optics", nowMs = 100L)
            assertEquals("offline", out1.engine)
            assertFalse(out1.isOutdated(StudioPresetsEngine.computeSourceHash(v1)))
            assertTrue(out1.isOutdated(StudioPresetsEngine.computeSourceHash(v2)))
            assertFalse(out1.canRevert)

            val out2 = StudioPresetsEngine.generateOffline(kind, v2, title = "Optics", nowMs = 200L, previous = out1)
            assertTrue(out2.canRevert)
            assertFalse(out2.isOutdated(StudioPresetsEngine.computeSourceHash(v2)))

            val reverted = out2.revertToPrevious()
            assertEquals(out1.markdown, reverted.markdown)
            assertEquals(out1.sourceHash, reverted.sourceHash)
            assertFalse(reverted.canRevert)
        }
    }

    @Test
    fun invertedIndexSearchHighlightsMarksFiltersAndExcludesLockedText() {
        NoteSearchIndex.clear()
        val v0 = NoteSearchIndex.currentIndexVersion()

        val publicDeck = NoteDeck(
            id = "d_pub",
            folderName = "Physics",
            title = "Electrostatics",
            tags = listOf("jee", "gauss"),
            updatedAtMs = 5_000L,
            pages = listOf(
                NotePage(
                    pageId = "p_pub_1",
                    recognizedText = "Coulomb force follows inverse square law",
                    updatedAtMs = 5_000L
                )
            )
        )
        val lockedDeck = NoteDeck(
            id = "d_lock",
            folderName = "Private",
            title = "Secret Diary",
            isLocked = true,
            tags = listOf("private"),
            updatedAtMs = 9_000L,
            pages = listOf(
                NotePage(
                    pageId = "p_lock_1",
                    recognizedText = "TOPSECRETKEYWORD hidden vault text",
                    updatedAtMs = 9_000L
                )
            )
        )

        NoteSearchIndex.rebuildAll(listOf(publicDeck, lockedDeck))
        assertTrue(NoteSearchIndex.currentIndexVersion() > v0)
        assertEquals(setOf("p_pub_1"), NoteSearchIndex.lookupToken("coulomb"))
        assertTrue("Locked token must NEVER enter inverted index", NoteSearchIndex.lookupToken("topsecretkeyword").isEmpty())

        assertTrue(NoteSearchIndex.search("topsecretkeyword").isEmpty())

        val filtered = NoteSearchIndex.search("coulomb", filters = NoteSearchFilters(tag = "gauss", kind = "hwr", sinceMs = 1_000L))
        assertEquals(1, filtered.size)
        assertEquals(1, filtered.single().pageNumber)
        assertEquals(
            "Coulomb force follows <mark>inverse</mark> square law",
            NoteSearchIndex.highlightSnippet("Coulomb force follows inverse square law", "inverse")
        )

        NoteSearchIndex.removeDeck("d_pub")
        assertTrue(NoteSearchIndex.lookupToken("coulomb").isEmpty())
        assertTrue(NoteSearchIndex.search("coulomb").isEmpty())
        NoteSearchIndex.clear()
    }

    @Test
    fun folderClosureTreeTagFilteringAndTrashAutoPurgeWork() {
        val tree = CategoryTreeClosure()
        val root = tree.createFolder("JEE")
        val phy = tree.createFolder("Physics", parentId = root.id)
        val mech = tree.createFolder("Mechanics", parentId = phy.id)

        assertEquals(listOf(root.id, phy.id, mech.id), tree.breadcrumbsFor(mech.id).map { it.id })
        assertFalse("Cycle move must be rejected", tree.moveFolder(root.id, mech.id))

        assertTrue(tree.renameFolder(mech.id, "Classical Mechanics"))
        assertEquals("Classical Mechanics", tree.getFolder(mech.id)?.name)

        val d1 = NoteDeck(id = "d1", folderName = "Physics", title = "NLM", tags = listOf("physics", "nlm"))
        val d2 = NoteDeck(id = "d2", folderName = "Maths", title = "Vectors", tags = listOf("maths", "vectors"))
        assertEquals(listOf("d1"), TagFilterLogic.filterDecksByTags(listOf(d1, d2), setOf("nlm")).map { it.id })

        val now = 100L * 24L * 60L * 60L * 1000L
        val trashedOld = TrashLifecycle.softDelete(d1, nowMs = now - TrashLifecycle.RETENTION_MS - 1_000L)
        val trashedNew = TrashLifecycle.softDelete(d2, nowMs = now - 2_000L)
        val (expired, retained) = TrashLifecycle.partitionPurgeable(listOf(trashedOld, trashedNew), now)
        assertEquals(listOf("d1"), expired.map { it.id })
        assertEquals(listOf("d2"), retained.map { it.id })
    }

    @Test
    fun multiLangOcrSupportsAllSevenLanguagesAndFormatsMarkdownOffline() = runBlocking {
        assertEquals(
            listOf("eng", "tur", "hin", "ara", "chi_sim", "jpn", "kor"),
            OcrLanguage.ALL_CODES
        )
        val parsed = OcrLanguage.parseSpec("eng+hin+jpn")
        assertEquals("eng+hin+jpn", OcrLanguage.formatSpec(parsed))

        val fakeBridge = object : TesseractOcrBridge {
            override fun isLanguageLoaded(language: OcrLanguage): Boolean = true
            override suspend fun recognize(imageBytes: ByteArray, languages: List<OcrLanguage>): String =
                "  E = mc^2  \r\n   Newton's   Law  \n\n"
        }
        try {
            MultiLangOcrEngine.attachLazyBridge(fakeBridge)
            val text = MultiLangOcrEngine.recognizeBytesOffline(byteArrayOf(1, 2, 3), parsed)
            assertNotNull(text)
            val md = MultiLangOcrEngine.formatAsMarkdownSection(text, parsed)
            assertTrue(md.startsWith("## OCR Extract (eng+hin+jpn)"))
            assertTrue(md.contains("E = mc^2"))
            assertTrue(md.contains("Newton's Law"))
        } finally {
            MultiLangOcrEngine.attachLazyBridge(null)
        }
    }

    @Test
    fun multiPageCanvasSchemaRoundtripsAndLassoManipulatesBlocks() {
        val stroke = SharedStroke("s1", 0xFFFFFFFFL, 3f, listOf(NormalizedPoint(0.1f, 0.1f), NormalizedPoint(0.3f, 0.3f)))
        val tb = ExtraBlock.TextBlock(id = "t1", x = 0.2f, y = 0.2f, width = 0.3f, height = 0.1f, content = "## Heading")
        val ib = ExtraBlock.ImageBlock(id = "i1", x = 0.25f, y = 0.4f, width = 0.3f, height = 0.2f, uri = "content://img/1")
        val page = NotePage(pageId = "pg1", template = "RULED", strokes = listOf(stroke), extraBlocks = listOf(tb, ib))

        val schema = CanvasPageSchema.fromNotePage(page)
        val roundtrip = CanvasPageSchema.fromJson(schema.toJson())
        assertNotNull(roundtrip)
        assertEquals("RULED", roundtrip?.bg)
        assertEquals(1, roundtrip?.strokes?.size)
        assertEquals(1, roundtrip?.textBlocks?.size)
        assertEquals(1, roundtrip?.imageBlocks?.size)

        val blocks = listOf<ExtraBlock>(tb, ib)
        val selected = BlockLassoEngine.selectBlocksInRect(blocks, 0.15f, 0.15f, 0.6f, 0.65f)
        assertEquals(setOf("t1", "i1"), selected)

        val moved = BlockLassoEngine.moveSelectedBlocks(blocks, setOf("t1"), dx = 0.1f, dy = 0.05f)
        assertEquals(0.3f, moved.first { it.id == "t1" }.x, 0.0001f)
        assertEquals(0.25f, moved.first { it.id == "i1" }.x, 0.0001f)

        val scaled = BlockLassoEngine.scaleSelectedBlocks(blocks, setOf("t1"), scaleFactor = 1.5f, pivotX = 0.2f, pivotY = 0.2f)
        assertEquals(0.45f, scaled.first { it.id == "t1" }.width, 0.0001f)

        val (withCopies, newIds) = BlockLassoEngine.duplicateSelectedBlocks(blocks, setOf("t1", "i1"))
        assertEquals(4, withCopies.size)
        assertEquals(2, newIds.size)
        assertNotEquals("t1", newIds.first())
    }
}
