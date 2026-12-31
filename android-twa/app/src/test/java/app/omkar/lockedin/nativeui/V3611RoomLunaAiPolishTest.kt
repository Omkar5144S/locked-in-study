package app.omkar.lockedin.nativeui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import app.omkar.lockedin.nativeui.ai.TutorMode
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.study.OfflineStudyEngine
import app.omkar.lockedin.nativeui.sync.HybridLogicalClock
import app.omkar.lockedin.nativeui.ui.ai.AiDoubtResponseCache
import app.omkar.lockedin.nativeui.ui.ai.AiDoubtViewModel
import app.omkar.lockedin.nativeui.ui.ai.AiTypingIndicator
import app.omkar.lockedin.nativeui.ui.ai.DoubtHistoryEntry
import app.omkar.lockedin.nativeui.ui.ai.StreamDeltaThrottle
import app.omkar.lockedin.nativeui.ui.components.DownloadDidYouKnowTipCard
import app.omkar.lockedin.nativeui.ui.components.LinearWavyProgressIndicator
import app.omkar.lockedin.nativeui.ui.components.ThemeAwareSpotlightOverlay
import app.omkar.lockedin.nativeui.ui.home.LunaPhysicsEngine
import app.omkar.lockedin.nativeui.ui.home.LunaPhysicsState
import app.omkar.lockedin.nativeui.ui.notebook.CanvasFocusChrome
import app.omkar.lockedin.nativeui.ui.rooms.DualWhiteboardState
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.RoomConnectionState
import app.omkar.lockedin.nativeui.ui.rooms.RoomDataChannelQueue
import app.omkar.lockedin.nativeui.ui.rooms.RoomPresenceAwarenessBanner
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardEvent
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel
import app.omkar.lockedin.nativeui.ui.theme.LockedInTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.abs
import kotlin.random.Random

/**
 * v3.6.11 G5 verification suite:
 * - G1: RoomDataChannelQueue offline queuing/dedup/replay + deterministic 100-trial HLC merge
 *       convergence + RoomPresenceAwarenessBanner 4-state lifecycle.
 * - G2: LunaPhysicsEngine momentum decay, 4-edge elastic bounce (restitution ~0.70), idle float,
 *       and freeRoam removal of the 120dp corner boundary.
 * - G3: StreamDeltaThrottle (max 60ms), AiDoubtResponseCache LRU hit/eviction, 5-turn (10-msg)
 *       context window, clickable NoteCitation retrieval, disclaimer, and AiTypingIndicator.
 * - G4: ThemeAwareSpotlightOverlay dark-mode compositing, lambda LinearWavyProgressIndicator,
 *       and non-destructive CanvasFocusChrome alpha fade without relayout.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w480dp-h1000dp-mdpi")
class V3611RoomLunaAiPolishTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun resolveRepoFile(relativeFromRoot: String): File = listOf(
        File(relativeFromRoot),
        File("../$relativeFromRoot"),
        File("../../$relativeFromRoot")
    ).first { it.exists() }

    // -------------------------------------------------------------------------
    // G1: Room Collaboration, Queue Replay & HLC Merge Convergence
    // -------------------------------------------------------------------------

    @Test
    fun g1DataChannelQueueDedupsReplaysAndClearsDeterministically() {
        val queue = RoomDataChannelQueue(maxEntries = 10)
        assertFalse("Non-whiteboard packet must not be queued", queue.enqueue("laser|0.1|0.2|123"))

        val s1v1 = SharedStroke(
            id = "s1",
            colorArgb = 0xFFFFFFFFL,
            thickness = 2f,
            points = listOf(NormalizedPoint(0.1f, 0.1f), NormalizedPoint(0.2f, 0.2f)),
            authorUid = "devA",
            epoch = 1,
            createdAtMs = 1000L,
            hlcTimestamp = "000000000001000-0001-devA"
        )
        val s1v2 = s1v1.copy(colorArgb = 0xFF00FF00L, hlcTimestamp = "000000000001005-0001-devA")
        val s2 = s1v1.copy(id = "s2", hlcTimestamp = "000000000001006-0001-devA")

        assertTrue(queue.enqueue(WhiteboardModel.encode(WhiteboardEvent.Stroke(s1v1))))
        assertTrue(queue.enqueue(WhiteboardModel.encode(WhiteboardEvent.Stroke(s1v2))))
        assertTrue(queue.enqueue(WhiteboardModel.encode(WhiteboardEvent.Stroke(s2))))
        assertEquals("Duplicate stroke ID must coalesce to latest", 2, queue.size())

        val drained = queue.drain()
        assertEquals(2, drained.size)
        assertEquals(0, queue.size())
        val firstDecoded = WhiteboardModel.decode(drained[0]) as WhiteboardEvent.Stroke
        assertEquals("s1", firstDecoded.value.id)
        assertEquals(0xFF00FF00L, firstDecoded.value.colorArgb)

        // Undo removes superseded stroke; Clear empties prior queued packets.
        assertTrue(queue.enqueue(WhiteboardModel.encode(WhiteboardEvent.Stroke(s1v1))))
        assertTrue(queue.enqueue(WhiteboardModel.encode(WhiteboardEvent.Undo("s1"))))
        assertEquals(1, queue.size())
        assertTrue(queue.enqueue(WhiteboardModel.encode(WhiteboardEvent.Clear)))
        assertEquals(1, queue.size())
        assertTrue(WhiteboardModel.decode(queue.drain().single()) is WhiteboardEvent.Clear)
    }

    @Test
    fun g1OfflineDeviceAAndDeviceBStrokesReplayAndConvergeDeterministically() {
        val rng = Random(361101L)
        repeat(100) { trial ->
            val clockA = HybridLogicalClock("devA") { 1_750_000_000_000L + trial * 500L }
            val clockB = HybridLogicalClock("devB") { 1_750_000_000_000L + trial * 500L + rng.nextLong(-100L, 100L) }
            val queueA = RoomDataChannelQueue()
            val queueB = RoomDataChannelQueue()

            val strokesA = (1..rng.nextInt(1, 5)).map { idx ->
                val ts = clockA.now()
                SharedStroke(
                    id = "a_${trial}_$idx",
                    colorArgb = 0xFF38BDF8L,
                    thickness = 3f,
                    points = listOf(NormalizedPoint(0.1f * idx, 0.2f), NormalizedPoint(0.1f * idx + 0.04f, 0.24f)),
                    authorUid = "devA",
                    epoch = 2,
                    createdAtMs = ts.physicalMs,
                    hlcTimestamp = ts.toHlcString()
                ).also { queueA.enqueue(WhiteboardModel.encode(WhiteboardEvent.Stroke(it))) }
            }
            val strokesB = (1..rng.nextInt(1, 5)).map { idx ->
                val ts = clockB.now()
                SharedStroke(
                    id = "b_${trial}_$idx",
                    colorArgb = 0xFFF43F5EL,
                    thickness = 3f,
                    points = listOf(NormalizedPoint(0.3f, 0.1f * idx), NormalizedPoint(0.34f, 0.1f * idx + 0.04f)),
                    authorUid = "devB",
                    epoch = 2,
                    createdAtMs = ts.physicalMs,
                    hlcTimestamp = ts.toHlcString()
                ).also { queueB.enqueue(WhiteboardModel.encode(WhiteboardEvent.Stroke(it))) }
            }

            // Reconnect: drain queued packets from both peers and merge in opposite orders.
            val replayedFromA = queueA.drain().map { (WhiteboardModel.decode(it) as WhiteboardEvent.Stroke).value }
            val replayedFromB = queueB.drain().map { (WhiteboardModel.decode(it) as WhiteboardEvent.Stroke).value }

            val mergedOnA = WhiteboardModel.mergeRemoteShared(
                state = DualWhiteboardState(clearEpoch = 2, sharedStrokes = strokesA),
                remoteStrokes = replayedFromB.shuffled(rng),
                remoteClearEpoch = 2,
                pendingLocalStrokes = strokesA
            )
            val mergedOnB = WhiteboardModel.mergeRemoteShared(
                state = DualWhiteboardState(clearEpoch = 2, sharedStrokes = strokesB),
                remoteStrokes = replayedFromA.shuffled(rng),
                remoteClearEpoch = 2,
                pendingLocalStrokes = strokesB
            )

            val expected = strokesA.size + strokesB.size
            assertEquals("Trial $trial: Device A lost strokes", expected, mergedOnA.sharedStrokes.size)
            assertEquals("Trial $trial: Device B lost strokes", expected, mergedOnB.sharedStrokes.size)
            assertEquals(mergedOnA.sharedStrokes.map { it.id }, mergedOnB.sharedStrokes.map { it.id })
            assertEquals(mergedOnA.sharedStrokes, mergedOnB.sharedStrokes)
        }
    }

    @Test
    fun g1PresenceBannerDisplaysFourConnectionStatesAndPendingCount() {
        var state by mutableStateOf(RoomConnectionState.CONNECTING)
        var pending by mutableStateOf(0)
        composeRule.setContent {
            LockedInTheme {
                RoomPresenceAwarenessBanner(
                    participantNames = listOf("Omkar", "Riya"),
                    activeEditorNames = listOf("Riya"),
                    isOfflineFallback = state == RoomConnectionState.OFFLINE,
                    pendingStrokeCount = pending,
                    connectionState = state
                )
            }
        }
        composeRule.onNodeWithText("Connecting · 2 in room").assertIsDisplayed()

        composeRule.runOnIdle { state = RoomConnectionState.CONNECTED }
        composeRule.onNodeWithText("2 active in room").assertIsDisplayed()
        composeRule.onNodeWithText("LIVE").assertIsDisplayed()

        composeRule.runOnIdle {
            state = RoomConnectionState.RECONNECTING
            pending = 3
        }
        composeRule.onNodeWithText("Reconnecting · Syncing room…").assertIsDisplayed()
        composeRule.onNodeWithText("3 queued").assertIsDisplayed()

        composeRule.runOnIdle { state = RoomConnectionState.OFFLINE }
        composeRule.onNodeWithText("Offline · Sync paused (local fallback)").assertIsDisplayed()
        composeRule.onNodeWithText("Offline fallback — 3 stroke(s) queued to sync").assertIsDisplayed()
    }

    // -------------------------------------------------------------------------
    // G2: Luna Mascot Freedom, Momentum Decay & Edge-Bounce Physics
    // -------------------------------------------------------------------------

    @Test
    fun g2LunaPhysicsBouncesAllEdgesWithRestitutionAndDecaysToRest() {
        assertEquals(0.70f, LunaPhysicsEngine.DEFAULT_RESTITUTION, 0.001f)

        // Right-edge collision reverses X velocity scaled by friction * restitution (~0.70).
        val hitRight = LunaPhysicsEngine.step(
            state = LunaPhysicsState(x = 995f, y = 400f, vx = 1000f, vy = 0f),
            dtSec = 0.016f,
            maxX = 1000f,
            maxY = 800f,
            gravityPxS2 = 0f,
            friction = 1.0f,
            restitution = 0.70f
        )
        assertEquals(1000f, hitRight.x, 0.001f)
        assertEquals(-700f, hitRight.vx, 0.5f)
        assertTrue(hitRight.bouncedEdge)

        // Left-edge collision.
        val hitLeft = LunaPhysicsEngine.step(
            state = LunaPhysicsState(x = 2f, y = 400f, vx = -500f, vy = 0f),
            dtSec = 0.016f,
            maxX = 1000f,
            maxY = 800f,
            gravityPxS2 = 0f,
            friction = 1.0f,
            restitution = 0.70f
        )
        assertEquals(0f, hitLeft.x, 0.001f)
        assertEquals(350f, hitLeft.vx, 0.5f)

        // Top & bottom edges.
        val hitTop = LunaPhysicsEngine.step(
            state = LunaPhysicsState(x = 200f, y = 1f, vx = 0f, vy = -400f),
            dtSec = 0.016f,
            maxX = 1000f,
            maxY = 800f,
            gravityPxS2 = 0f,
            friction = 1.0f,
            restitution = 0.70f
        )
        assertEquals(0f, hitTop.y, 0.001f)
        assertEquals(280f, hitTop.vy, 0.5f)

        val hitBottom = LunaPhysicsEngine.step(
            state = LunaPhysicsState(x = 200f, y = 799f, vx = 0f, vy = 600f),
            dtSec = 0.016f,
            maxX = 1000f,
            maxY = 800f,
            gravityPxS2 = 0f,
            friction = 1.0f,
            restitution = 0.70f
        )
        assertEquals(800f, hitBottom.y, 0.001f)
        assertEquals(-420f, hitBottom.vy, 0.5f)

        // Momentum decay stops Luna smoothly within bounds.
        var cur = LunaPhysicsState(x = 100f, y = 200f, vx = 1800f, vy = -1200f)
        repeat(240) {
            cur = LunaPhysicsEngine.step(cur, dtSec = 0.016f, maxX = 1000f, maxY = 800f)
        }
        assertEquals(0f, cur.vx, 0.001f)
        assertEquals(0f, cur.vy, 0.001f)
        assertTrue(cur.x in 0f..1000f && cur.y in 0f..800f)

        // Sinusoidal idle float stays bounded and deterministic.
        assertEquals(0f, LunaPhysicsEngine.idleFloatOffsetPx(0f, 4f), 0.001f)
        assertEquals(4f, LunaPhysicsEngine.idleFloatOffsetPx((PI / 2.0).toFloat(), 4f), 0.001f)

        // NativeMainActivity enables freeRoam without corner size trap.
        val petSrc = resolveRepoFile("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/ArlunaCanvasPet.kt").readText()
        val mainSrc = resolveRepoFile("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt").readText()
        assertTrue(petSrc.contains("freeRoam: Boolean = false"))
        assertTrue(petSrc.contains("modifier.fillMaxSize().zIndex(10f)"))
        assertTrue(petSrc.contains("Spring.DampingRatioMediumBouncy"))
        assertTrue(petSrc.contains("Spring.StiffnessMedium"))
        assertTrue(mainSrc.contains("freeRoam = true"))
    }

    // -------------------------------------------------------------------------
    // G3: AI Tutor Streaming Throttle, Caching, Context Window & Citations
    // -------------------------------------------------------------------------

    @Test
    fun g3StreamThrottleCacheContextWindowAndCitationsWork(): Unit {
        val nowMs = AtomicLong(1000L)
        val throttle = StreamDeltaThrottle(minIntervalMs = 60L) { nowMs.get() }
        assertEquals("Hello", throttle.onDelta("Hello"))
        nowMs.set(1020L)
        assertNull("Burst within 60ms must be throttled", throttle.onDelta(" world"))
        nowMs.set(1060L)
        assertEquals("Hello world!", throttle.onDelta("!"))
        assertEquals("Hello world!", throttle.flush())

        // Response cache normalizes whitespace/case and evicts LRU.
        val cache = AiDoubtResponseCache(maxEntries = 2)
        val e1 = DoubtHistoryEntry("1", 1L, "JEE", "Physics", TutorMode.STEP_BY_STEP, "What is torque?", "tau = r x F", "Offline", "extractive-v1")
        val e2 = e1.copy(id = "2", question = "What is flux?", answer = "Phi = E.A")
        val e3 = e1.copy(id = "3", question = "What is Ohm law?", answer = "V = IR")
        cache.put("Physics", TutorMode.STEP_BY_STEP, "What is torque?", e1)
        cache.put("Physics", TutorMode.STEP_BY_STEP, "What is flux?", e2)
        assertNotNull(cache.get("physics", TutorMode.STEP_BY_STEP, "  what   is torque? "))
        cache.put("Physics", TutorMode.STEP_BY_STEP, "What is Ohm law?", e3)
        assertNull("Least-recently-used flux entry should be evicted", cache.get("Physics", TutorMode.STEP_BY_STEP, "What is flux?"))
        assertNotNull(cache.get("Physics", TutorMode.STEP_BY_STEP, "What is torque?"))

        // Context window supports 5 prior Q/A turns = 10 messages.
        assertEquals(5, AiDoubtViewModel.MAX_CONTEXT_TURNS)
        val restSrc = resolveRepoFile("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ai/AiRestClient.kt").readText()
        assertTrue(restSrc.contains("history.takeLast(10)"))
        assertFalse(restSrc.contains("history.takeLast(8)"))

        // Source citations extracted cleanly from notes.
        val citations = OfflineStudyEngine.retrieveNoteCitations(
            question = "Explain Gauss law electric flux",
            notes = listOf(
                "note_elec" to "Gauss law relates electric flux through a closed surface to the enclosed charge.",
                "note_chem" to "Thermodynamics studies enthalpy and entropy changes during chemical reactions."
            ),
            noteTitles = mapOf("note_elec" to "Electrostatics", "note_chem" to "Thermochemistry")
        )
        assertEquals(1, citations.size)
        assertEquals("note_elec", citations.single().noteId)
        assertEquals("Electrostatics", citations.single().title)
        assertTrue(AiDoubtViewModel.GENERAL_KNOWLEDGE_DISCLAIMER.contains("General knowledge disclaimer"))

        // Typing indicator renders with accessibility label.
        composeRule.setContent {
            LockedInTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    AiTypingIndicator()
                }
            }
        }
        composeRule.onNodeWithContentDescription("Sensei is thinking").assertIsDisplayed()
        composeRule.onNodeWithText("Sensei is thinking").assertIsDisplayed()
    }

    // -------------------------------------------------------------------------
    // G4: Theme-Aware Spotlight, Lambda Wavy Progress & Non-Destructive Focus
    // -------------------------------------------------------------------------

    @Test
    fun g4SpotlightWavyLambdaAndFocusModeFadeWithoutRelayout() {
        var progress by mutableFloatStateOf(0.35f)
        var strokeActive by mutableStateOf(false)
        var topBefore = -1f
        var topAfter = -1f

        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    LinearWavyProgressIndicator(progress = { progress })
                    DownloadDidYouKnowTipCard()
                    CanvasFocusChrome(isStrokeActive = strokeActive) {
                        Text(
                            text = "Canvas Toolbar",
                            modifier = Modifier.onGloballyPositioned { coords ->
                                val y = coords.boundsInRoot().top
                                if (!strokeActive) topBefore = y else topAfter = y
                            }
                        )
                    }
                    ThemeAwareSpotlightOverlay(
                        title = "AI Studio Discovery",
                        body = "High-contrast dark-mode overlay.",
                        onDismiss = {}
                    )
                }
            }
        }
        composeRule.onNodeWithContentDescription("Model download progress 35 percent").assertIsDisplayed()
        composeRule.onNodeWithText("Did you know?").assertIsDisplayed()
        composeRule.onNodeWithText("AI Studio Discovery").assertIsDisplayed()
        composeRule.onNodeWithText("Got it").assertIsDisplayed()

        composeRule.runOnIdle { strokeActive = true }
        composeRule.waitForIdle()
        // Same node stays laid out at identical bounds while fading alpha via graphicsLayer.
        assertTrue(topBefore >= 0f)
        if (topAfter >= 0f) {
            assertTrue("Focus fade must not shift layout", abs(topAfter - topBefore) < 0.5f)
        }
        composeRule.onNodeWithText("Canvas Toolbar").assertIsDisplayed()
    }
}
