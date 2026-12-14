package app.omkar.lockedin.nativeui.ui.ai

import app.omkar.lockedin.nativeui.ui.navigation.RailCollapseLogic
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Release207TheaterTest {

    // ---- Step 1: auto-collapsing rail -------------------------------------

    @Test
    fun `rail is 72dp expanded and 44dp collapsed, a 28dp gain for the video`() {
        assertEquals(72f, RailCollapseLogic.widthDp(collapsed = false), 0.0001f)
        assertEquals(44f, RailCollapseLogic.widthDp(collapsed = true), 0.0001f)
        assertEquals(28f, RailCollapseLogic.widthGainDp(), 0.0001f)
        assertEquals(
            RailCollapseLogic.EXPANDED_WIDTH_DP - RailCollapseLogic.COLLAPSED_WIDTH_DP,
            RailCollapseLogic.widthGainDp(),
            0.0001f
        )
    }

    @Test
    fun `rail collapses only while playing, unrevealed, and idle for 3 seconds`() {
        assertFalse(RailCollapseLogic.isCollapsed(isVideoPlaying = true, idleMs = 0L, manuallyRevealed = false))
        assertFalse(RailCollapseLogic.isCollapsed(isVideoPlaying = true, idleMs = 2999L, manuallyRevealed = false))
        assertTrue(RailCollapseLogic.isCollapsed(isVideoPlaying = true, idleMs = 3000L, manuallyRevealed = false))
        assertTrue(RailCollapseLogic.isCollapsed(isVideoPlaying = true, idleMs = 60_000L, manuallyRevealed = false))
        // A manual reveal (tap / edge swipe) holds the rail open.
        assertFalse(RailCollapseLogic.isCollapsed(isVideoPlaying = true, idleMs = 60_000L, manuallyRevealed = true))
        // No playback, no collapse — the normal landscape rail stays 72 dp.
        assertFalse(RailCollapseLogic.isCollapsed(isVideoPlaying = false, idleMs = 60_000L, manuallyRevealed = false))
        assertEquals(3000L, RailCollapseLogic.AUTO_HIDE_MS)
    }

    // ---- Step 3: split layout rules ----------------------------------------

    @Test
    fun `split drawer is 35 percent of the container with a 280dp floor`() {
        assertEquals(350f, TheaterLayoutLogic.drawerWidthDp(1000f), 0.0001f)
        assertEquals(280f, TheaterLayoutLogic.drawerWidthDp(800f), 0.0001f)
        assertEquals(280f, TheaterLayoutLogic.drawerWidthDp(600f), 0.0001f)
        assertEquals(280f, TheaterLayoutLogic.drawerWidthDp(320f), 0.0001f)
        // Degenerate container never exceeds what exists.
        assertEquals(280f, TheaterLayoutLogic.drawerWidthDp(0f), 0.0001f)
        assertEquals(0.35f, TheaterLayoutLogic.DRAWER_FRACTION, 0.0001f)
        assertEquals(280f, TheaterLayoutLogic.DRAWER_MIN_WIDTH_DP, 0.0001f)
    }

    @Test
    fun `split study is landscape only, portrait always stays cinema`() {
        assertEquals(TheaterMode.SPLIT, TheaterLayoutLogic.effectiveMode(TheaterMode.SPLIT, isLandscape = true))
        assertEquals(TheaterMode.CINEMA, TheaterLayoutLogic.effectiveMode(TheaterMode.SPLIT, isLandscape = false))
        assertEquals(TheaterMode.CINEMA, TheaterLayoutLogic.effectiveMode(TheaterMode.CINEMA, isLandscape = true))
        assertEquals(TheaterMode.CINEMA, TheaterLayoutLogic.effectiveMode(TheaterMode.CINEMA, isLandscape = false))
    }

    @Test
    fun `drawer slide and tab crossfade constants match the spec`() {
        assertEquals(0.8f, TheaterLayoutLogic.DRAWER_SLIDE_DAMPING, 0.0001f)
        assertEquals(120, TheaterLayoutLogic.TAB_CROSSFADE_MS)
        assertEquals(3000L, TheaterLayoutLogic.CONTROLS_AUTO_HIDE_MS)
    }

    // ---- Step 3: timestamped notes -----------------------------------------

    @Test
    fun `timestamp formatting covers minutes hours and clamping`() {
        assertEquals("0:00", TheaterLayoutLogic.formatTimestamp(0f))
        assertEquals("0:09", TheaterLayoutLogic.formatTimestamp(9f))
        assertEquals("1:05", TheaterLayoutLogic.formatTimestamp(65f))
        assertEquals("12:34", TheaterLayoutLogic.formatTimestamp(754f))
        assertEquals("59:59", TheaterLayoutLogic.formatTimestamp(3599f))
        assertEquals("1:00:00", TheaterLayoutLogic.formatTimestamp(3600f))
        assertEquals("1:01:01", TheaterLayoutLogic.formatTimestamp(3661.7f))
        assertEquals("0:00", TheaterLayoutLogic.formatTimestamp(-30f))
        assertEquals("0:00", TheaterLayoutLogic.formatTimestamp(Float.NaN))
    }

    @Test
    fun `notes codec round-trips pipes backslashes newlines and unicode`() {
        val notes = listOf(
            TimestampedNote("n1", "vid1", 12f, "plain note", 100L),
            TimestampedNote("n2", "vid1", 754f, "with | pipe and \\ backslash", 200L),
            TimestampedNote("n3", "vid1", 3600f, "line one\nline two | दर", 300L)
        )
        val decoded = TimestampedNotesStore.decode(TimestampedNotesStore.encode(notes))
        assertEquals(3, decoded.size)
        assertEquals("n1", decoded[0].id)
        assertEquals(12f, decoded[0].second, 0.0001f)
        assertEquals("plain note", decoded[0].text)
        assertEquals("with | pipe and \\ backslash", decoded[1].text)
        assertEquals(754f, decoded[1].second, 0.0001f)
        assertEquals("line one\nline two | दर", decoded[2].text)
        assertEquals(300L, decoded[2].createdAtMs)
    }

    @Test
    fun `notes decode sorts by second and ignores malformed lines`() {
        val raw = listOf(
            "n2|754.0|200|later note",
            "garbage line without pipes",
            "n1|12.0|100|earlier note",
            "|12.0|100|missing id",
            "n3|notanumber|300|bad second"
        ).joinToString("\n")
        val decoded = TimestampedNotesStore.decode(raw)
        assertEquals(2, decoded.size)
        assertEquals("n1", decoded[0].id)
        assertEquals("n2", decoded[1].id)
        assertTrue(TimestampedNotesStore.decode(null).isEmpty())
        assertTrue(TimestampedNotesStore.decode("").isEmpty())
        assertTrue(TimestampedNotesStore.decode("   ").isEmpty())
    }

    @Test
    fun `note store keys are per video`() {
        assertEquals("notes_videoA", TimestampedNotesStore.notesKey("videoA"))
        assertEquals("scratch_videoA", TimestampedNotesStore.scratchKey("videoA"))
    }

    // ---- Step 3: scratchpad persistence via WhiteboardModel -----------------

    @Test
    fun `scratchpad strokes round-trip through WhiteboardModel serde`() {
        val strokes = listOf(
            SharedStroke(
                id = "s1",
                colorArgb = 0xFF112233,
                thickness = 6f,
                points = listOf(
                    NormalizedPoint(0.1f, 0.2f),
                    NormalizedPoint(0.4f, 0.2f),
                    NormalizedPoint(0.4f, 0.6f)
                ),
                createdAtMs = 42L
            ),
            SharedStroke(
                id = "s2",
                colorArgb = 0xFFFF2A85,
                thickness = 3f,
                points = listOf(NormalizedPoint(0.9f, 0.9f)),
                createdAtMs = 43L
            )
        )
        val restored = WhiteboardModel.deserializePersonalStrokes(
            WhiteboardModel.serializePersonalStrokes(strokes)
        )
        assertEquals(2, restored.size)
        assertEquals("s1", restored[0].id)
        assertEquals(0xFF112233, restored[0].colorArgb)
        assertEquals(6f, restored[0].thickness, 0.0001f)
        assertEquals(3, restored[0].points.size)
        assertEquals(0.4f, restored[0].points[1].x, 0.0001f)
        assertEquals(0.6f, restored[0].points[2].y, 0.0001f)
        assertEquals("s2", restored[1].id)
        assertEquals(1, restored[1].points.size)
        assertTrue(WhiteboardModel.deserializePersonalStrokes(null).isEmpty())
        assertTrue(WhiteboardModel.deserializePersonalStrokes("").isEmpty())
    }

    // ---- Step 2/3 acceptance arithmetic -------------------------------------

    @Test
    fun `seek target of a note is exactly its stored second`() {
        // Tapping a note seeks the player to note.second; the stored second
        // must survive the codec untouched (754 s == 12:34 acceptance case).
        val note = TimestampedNote("acc1", "vid", 754f, "acceptance note", 1L)
        val restored = TimestampedNotesStore.decode(TimestampedNotesStore.encode(listOf(note))).single()
        assertEquals(754f, restored.second, 0.0001f)
        assertEquals("12:34", TheaterLayoutLogic.formatTimestamp(restored.second))
    }
}
