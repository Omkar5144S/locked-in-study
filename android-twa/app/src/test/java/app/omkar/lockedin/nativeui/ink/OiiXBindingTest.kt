package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.util.UUID

class OiiXBindingTest {

    private fun makeStroke(id: String = UUID.randomUUID().toString(), x: Float = 0.2f) = SharedStroke(
        id = id,
        colorArgb = 0xFFFFFFFFL,
        thickness = 3f,
        points = listOf(NormalizedPoint(x, 0.2f), NormalizedPoint(x + 0.1f, 0.3f))
    )

    @Test
    fun strokeUuidHelpers_preserveValidUuid_deterministicForLegacy_generateForBlank() {
        val u = UUID.randomUUID()
        val sUuid = makeStroke(id = u.toString())
        assertEquals(u, sUuid.toUUID())
        assertEquals(u.toString(), sUuid.toUUIDString())

        val legacyA = OiiXBinding.toUUID("legacy-stroke-42")
        val legacyB = OiiXBinding.toUUID("legacy-stroke-42")
        assertEquals(legacyA, legacyB)

        val migratedBlank = OiiXBinding.migrateStrokeId("")
        assertNotNull(OiiXBinding.parseUuidOrNull(migratedBlank))
        assertEquals("s-keep", OiiXBinding.migrateStrokeId("s-keep"))
    }

    @Test
    fun allSevenExtraBlocks_roundTripStrokeIds() {
        val id1 = UUID.randomUUID()
        val id2 = UUID.randomUUID()
        val blocks: List<ExtraBlock> = listOf(
            ExtraBlock.TextBlock(id = "t1", content = "Force", strokeIds = listOf(id1)),
            ExtraBlock.ImageBlock(id = "i1", uri = "/tmp/img.webp", strokeIds = listOf(id1, id2)),
            ExtraBlock.FormulaBlock(id = "f1", latex = "F=ma", strokeIds = listOf(id2)),
            ExtraBlock.CheckpointBlock(id = "cp1", checkpointId = "chk", label = "0:10", strokeIds = listOf(id1)),
            ExtraBlock.PyqBlock(id = "p1", pyqId = "q1", label = "PYQ", strokeIds = listOf(id2)),
            ExtraBlock.ErrorTagBlock(id = "e1", errorTagId = "err1", label = "Gap", strokeIds = listOf(id1, id2)),
            ExtraBlock.RetroBlock(id = "r1", retroId = "ret1", label = "Retro", strokeIds = listOf(id2))
        )

        val decoded = ExtraBlock.listFromJson(ExtraBlock.listToJson(blocks))
        assertEquals(7, decoded.size)
        assertEquals(blocks, decoded)
    }

    @Test
    fun undoAfterThreeConsecutiveConversions_preservesAllOriginalStrokeIdsAndBindings() {
        val s1 = makeStroke(x = 0.1f)
        val s2 = makeStroke(x = 0.3f)
        val s3 = makeStroke(x = 0.5f)
        val s1Id = s1.toUUID()
        val s2Id = s2.toUUID()
        val s3Id = s3.toUUID()

        val stack = NoteCommandStack()
        var state = NoteCommandState(strokes = listOf(s1, s2, s3), blocks = emptyList())

        // Conversion 1: s1 -> TextBlock
        val b1 = ExtraBlock.TextBlock(id = "b1", content = "v = u + at", strokeIds = listOf(s1Id))
        val c1 = NoteCommand.RestoreSnapshotCommand(
            oldState = state,
            newState = NoteCommandState(state.strokes.filterNot { it.id == s1.id }, state.blocks + b1)
        )
        state = c1.apply(state)
        stack.push(c1)

        // Conversion 2: s2 -> FormulaBlock
        val b2 = ExtraBlock.FormulaBlock(id = "b2", latex = "F = ma", strokeIds = listOf(s2Id))
        val c2 = NoteCommand.RestoreSnapshotCommand(
            oldState = state,
            newState = NoteCommandState(state.strokes.filterNot { it.id == s2.id }, state.blocks + b2)
        )
        state = c2.apply(state)
        stack.push(c2)

        // Conversion 3: s3 -> PyqBlock
        val b3 = ExtraBlock.PyqBlock(id = "b3", pyqId = "q_99", label = "PYQ 99", strokeIds = listOf(s3Id))
        val c3 = NoteCommand.RestoreSnapshotCommand(
            oldState = state,
            newState = NoteCommandState(state.strokes.filterNot { it.id == s3.id }, state.blocks + b3)
        )
        state = c3.apply(state)
        stack.push(c3)

        assertTrue(state.strokes.isEmpty())
        assertEquals(3, state.blocks.size)

        // Undo all 3 consecutive conversions
        state = stack.undo()!!.reverse(state)
        state = stack.undo()!!.reverse(state)
        state = stack.undo()!!.reverse(state)

        assertEquals(listOf(s1.id, s2.id, s3.id), state.strokes.map { it.id })
        assertTrue(state.blocks.isEmpty())
        assertEquals(listOf(s1), OiiXBinding.resolveStrokes(b1.strokeIds, state.strokes))
        assertEquals(listOf(s2), OiiXBinding.resolveStrokes(b2.strokeIds, state.strokes))
        assertEquals(listOf(s3), OiiXBinding.resolveStrokes(b3.strokeIds, state.strokes))
    }

    @Test
    fun legacyNoteWithoutStrokeIds_andStrokeIndices_migratesAndStaysStableOnReload() {
        val rawPage = JSONObject()
            .put("pageId", "legacy-page-1")
            .put(
                "strokes",
                JSONArray()
                    .put(
                        JSONObject()
                            .put("colorArgb", 0xFFFFFFFFL)
                            .put("thickness", 3.0)
                            .put("points", "0.1,0.1;0.4,0.4")
                    )
                    .put(
                        JSONObject()
                            .put("colorArgb", 0xFF00F5D4L)
                            .put("thickness", 4.0)
                            .put("points", "0.2,0.5;0.6,0.5")
                    )
            )
            .put(
                "extraBlocks",
                JSONArray().put(
                    JSONObject()
                        .put("type", ExtraBlock.TYPE_FORMULA)
                        .put("id", "fb-legacy")
                        .put("latex", "E=mc^2")
                        .put("strokeIndices", JSONArray().put(0).put(1).put(99))
                )
            )
        val rawDeck = JSONObject()
            .put("schema", "lockedin_notebook_v1")
            .put("id", "deck-legacy")
            .put("folderName", "Physics")
            .put("title", "Legacy")
            .put("pages", JSONArray().put(rawPage))

        val migrated = NotesStorage.deserializeDeck(rawDeck.toString())!!
        val p1 = migrated.pages.single()
        assertEquals(2, p1.strokes.size)
        val migratedUuid0 = OiiXBinding.parseUuidOrNull(p1.strokes[0].id)
        val migratedUuid1 = OiiXBinding.parseUuidOrNull(p1.strokes[1].id)
        assertNotNull(migratedUuid0)
        assertNotNull(migratedUuid1)

        val fb = p1.extraBlocks.single() as ExtraBlock.FormulaBlock
        assertEquals(listOf(migratedUuid0!!, migratedUuid1!!), fb.strokeIds)

        // Save and reload: IDs and block bindings must remain identical
        val resaved = NotesStorage.serializeDeck(migrated).toString()
        val reloaded = NotesStorage.deserializeDeck(resaved)!!
        val p2 = reloaded.pages.single()
        assertEquals(p1.strokes.map { it.id }, p2.strokes.map { it.id })
        assertEquals(fb.strokeIds, p2.extraBlocks.single().strokeIds)
    }

    @Test
    fun crossLinkPickers_andCloze_andSearchIndex_andFormulaBus_carryStrokeIds() = runBlocking {
        val s1 = makeStroke()
        val sid = s1.toUUID()
        val opt = CrossLinkPickerOption(id = "ent_1", title = "Title", subtitle = "Sub", timestampSec = 12)

        for (type in CrossLinkPickerType.entries) {
            val block = buildCrossLinkBlock(type, opt, strokeIds = listOf(sid))
            assertEquals(listOf(sid), block.strokeIds)
            assertEquals(listOf(s1), OiiXBinding.resolveStrokes(block.strokeIds, listOf(s1)))
        }

        val text = ExtraBlock.TextBlock(id = "t_cloze", content = "Law of inertia")
        val bound = ClozeMaskLogic.bindStrokeIds(text, listOf(sid, sid))
        assertEquals(listOf(sid), bound.strokeIds)
        assertEquals(listOf(s1), ClozeMaskLogic.resolveBoundStrokes(bound, listOf(s1)))

        val busDeferred = async { FormulaBlockChangeBus.blockEvents.first() }
        kotlinx.coroutines.yield()
        FormulaBlockChangeBus.notifyChanged(blockId = "fb_1", strokeIds = listOf(sid))
        val event = busDeferred.await()
        assertEquals("fb_1", event.blockId)
        assertEquals(listOf(sid), event.strokeIds)
        assertEquals(listOf(s1), FormulaBlockChangeBus.resolveStrokes(event, listOf(s1)))

        NoteSearchIndex.clear()
        val page = NotePage(pageId = "p_search", extraBlocks = listOf(bound))
        val deck = NoteDeck(id = "d_search", folderName = "Physics", title = "Laws", pages = listOf(page))
        NoteSearchIndex.indexDeck(deck)
        val hit = NoteSearchIndex.search("inertia").single()
        assertEquals(listOf(sid), hit.strokeIds)
        NoteSearchIndex.clear()
    }

    @Test
    fun allCommands_recordAffectedStrokeIds_andLegacySnapshotLoads() {
        val s1 = makeStroke()
        val s2 = makeStroke()
        val b = ExtraBlock.TextBlock(id = "b1", content = "hi", strokeIds = listOf(s1.toUUID()))
        val b2 = b.copy(strokeIds = listOf(s1.toUUID(), s2.toUUID()))
        val st1 = NoteCommandState(listOf(s1), emptyList())
        val st2 = NoteCommandState(listOf(s2), listOf(b))

        assertEquals(listOf(s1.toUUID()), NoteCommand.AddStroke(s1).affectedStrokeIds)
        assertEquals(listOf(s1.toUUID()), NoteCommand.DeleteStroke(s1.id, s1).affectedStrokeIds)
        assertEquals(listOf(s1.toUUID()), NoteCommand.EraseStroke(s1.id, s1).affectedStrokeIds)
        assertEquals(setOf(s1.toUUID(), s2.toUUID()), NoteCommand.PixelErase(s1, listOf(s2)).affectedStrokeIds.toSet())
        assertEquals(setOf(s1.toUUID(), s2.toUUID()), NoteCommand.BulkStrokeCommand(listOf(s1), listOf(s2)).affectedStrokeIds.toSet())
        assertEquals(listOf(s1.toUUID()), NoteCommand.AddBlock(b).affectedStrokeIds)
        assertEquals(listOf(s1.toUUID()), NoteCommand.DeleteBlock(b).affectedStrokeIds)
        assertEquals(setOf(s1.toUUID(), s2.toUUID()), NoteCommand.UpdateBlock(b, b2).affectedStrokeIds.toSet())
        assertEquals(setOf(s1.toUUID(), s2.toUUID()), NoteCommand.RestoreSnapshotCommand(st1, st2).affectedStrokeIds.toSet())

        NoteVersionSnapshotStore.clearCache()
        val dir = Files.createTempDirectory("oiix_snap").toFile()
        try {
            val oldSnapJson = """{"pageId":"pg","strokes":[{"colorArgb":4294967295,"thickness":3,"points":"0.1,0.1;0.3,0.3"}]}"""
            assertEquals(1, NoteVersionSnapshotStore.readSnapshotVersion(oldSnapJson))
            NoteVersionSnapshotStore.snapshot(dir, "pg", oldSnapJson, timestampMs = 100L)
            val loadedRaw = NoteVersionSnapshotStore.restoreSnapshot(dir, "pg", 100L)!!
            val deckJson = JSONObject()
                .put("id", "d")
                .put("folderName", "Physics")
                .put("title", "T")
                .put("pages", JSONArray().put(JSONObject(loadedRaw)))
            val loadedPage = NotesStorage.deserializeDeck(deckJson.toString())!!.pages.single()
            assertNotNull(OiiXBinding.parseUuidOrNull(loadedPage.strokes.single().id))

            val v2Snap = JSONObject(oldSnapJson).put("snapshotVersion", NoteVersionSnapshotStore.SNAPSHOT_SCHEMA_VERSION).toString()
            assertEquals(2, NoteVersionSnapshotStore.readSnapshotVersion(v2Snap))
        } finally {
            dir.deleteRecursively()
            NoteVersionSnapshotStore.clearCache()
        }
    }
}
