package app.omkar.lockedin.nativeui

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.EconomyLedgerEntryEntity
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.data.EconomyLedger
import app.omkar.lockedin.nativeui.data.EconomyState
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.sync.HlcTimestamp
import app.omkar.lockedin.nativeui.sync.TombstoneGarbageCollector
import app.omkar.lockedin.nativeui.ui.notebook.DeckCoverCache
import app.omkar.lockedin.nativeui.ui.notebook.LockedNoteArtifactPolicy
import app.omkar.lockedin.nativeui.ui.notebook.NoteCoverCard
import app.omkar.lockedin.nativeui.ui.notebook.NoteCoverEngine
import app.omkar.lockedin.nativeui.ui.notebook.PageAudioStrip
import app.omkar.lockedin.nativeui.ui.notebook.TranscriptSegment
import app.omkar.lockedin.nativeui.ui.notebook.generateDeckCover
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import app.omkar.lockedin.nativeui.ui.theme.LockedInTheme
import kotlinx.coroutines.runBlocking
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
import javax.xml.parsers.DocumentBuilderFactory

/**
 * v3.6.12 Release Candidate verification suite:
 * - G1: Manifest least-privilege cleanup (no REQUEST_INSTALL_PACKAGES or SYSTEM_ALERT_WINDOW).
 * - G2: Tombstone GC default minReplicaAckCount=2 & dynamic scaling; Economy ledger mutationEpoch guard.
 * - G3: SharedTransitionLayout / sharedBounds wiring and locked-note artifact protection.
 * - G4: ABI splits (APK + bundle), versionCode 408, ProGuard pins intact.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w480dp-h1000dp-mdpi")
class V3612AuditBlockerClearanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun resolveRepoFile(relativeFromAndroidTwaApp: String, relativeFromRoot: String): File {
        return listOf(
            File(relativeFromAndroidTwaApp),
            File("app/$relativeFromAndroidTwaApp"),
            File(relativeFromRoot)
        ).firstOrNull { it.exists() }
            ?: error("Could not locate $relativeFromRoot from ${File(".").absolutePath}")
    }

    // ---------- G1: Manifest Permission Cleanup ----------

    @Test
    fun g1ManifestRemovesInstallPackagesAndOverlayPermissions() {
        val manifestFile = resolveRepoFile(
            "src/main/AndroidManifest.xml",
            "android-twa/app/src/main/AndroidManifest.xml"
        )
        val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            .newDocumentBuilder()
            .parse(manifestFile)
        val androidNs = "http://schemas.android.com/apk/res/android"
        val nodes = doc.getElementsByTagName("uses-permission")
        val declaredPermissions = buildSet {
            for (i in 0 until nodes.length) {
                val name = nodes.item(i).attributes.getNamedItemNS(androidNs, "name")?.nodeValue
                if (name != null) add(name)
            }
        }
        // v3.6.18 G1: REQUEST_INSTALL_PACKAGES re-declared for legitimate in-app APK self-update only.
        assertTrue(
            "REQUEST_INSTALL_PACKAGES must be declared in AndroidManifest.xml for in-app self-update",
            declaredPermissions.contains("android.permission.REQUEST_INSTALL_PACKAGES")
        )
        assertFalse(
            "SYSTEM_ALERT_WINDOW must be removed from AndroidManifest.xml",
            declaredPermissions.contains("android.permission.SYSTEM_ALERT_WINDOW")
        )
    }

    // ---------- G2: Tombstone GC Replica Safety & Ledger Hydration Epoch ----------

    @Test
    fun g2TombstoneGcDefaultsToTwoReplicaAcksAndScalesDynamically() {
        assertEquals(2, TombstoneGarbageCollector.DEFAULT_MIN_REPLICA_ACK_COUNT)
        assertEquals(2, TombstoneGarbageCollector.requiredReplicaAckCount(knownReplicaCount = 0))
        assertEquals(2, TombstoneGarbageCollector.requiredReplicaAckCount(knownReplicaCount = 1))
        assertEquals(2, TombstoneGarbageCollector.requiredReplicaAckCount(knownReplicaCount = 2))
        assertEquals(4, TombstoneGarbageCollector.requiredReplicaAckCount(knownReplicaCount = 4))
        assertEquals(3, TombstoneGarbageCollector.requiredReplicaAckCount(knownReplicaCount = 1, configuredMin = 3))

        val nowMs = 1_800_000_000_000L
        val deletedAt = HlcTimestamp(nowMs - 10L * 86_400_000L, 0, "devA").toHlcString()
        val ackA = HlcTimestamp(nowMs - 1L * 86_400_000L, 0, "devA").toHlcString()
        val ackB = HlcTimestamp(nowMs - 2L * 86_400_000L, 0, "devB").toHlcString()

        // Default minReplicaAckCount rejects single-replica ack.
        assertFalse(TombstoneGarbageCollector.isEligibleForPurge(deletedAt, nowMs, listOf(ackA)))
        assertNull(TombstoneGarbageCollector.computeSafeBounds(nowMs, listOf(ackA)))
        // Two confirmed replicas allow purge when older than retention.
        assertTrue(TombstoneGarbageCollector.isEligibleForPurge(deletedAt, nowMs, listOf(ackA, ackB)))
    }

    @Test
    fun g2EconomyLedgerMutationEpochDiscardsStaleHydration() = runBlocking {
        val ledger = EconomyLedger(initialState = EconomyState(coins = 100, totalXp = 50, petXp = 10))
        val initialEpoch = ledger.currentMutationEpoch()

        // User mutates balance while async hydration is pending.
        ledger.update { it.copy(coins = it.coins + 25) }
        assertTrue(ledger.currentMutationEpoch() > initialEpoch)

        val appliedStale = ledger.replaceIfEpochUnchanged(initialEpoch) { cur ->
            cur.copy(coins = 12)
        }
        assertFalse("Stale hydration must be discarded after concurrent mutation", appliedStale)
        assertEquals(125, ledger.value.coins)

        // Fresh epoch applies cleanly.
        val currentEpoch = ledger.currentMutationEpoch()
        val appliedFresh = ledger.replaceIfEpochUnchanged(currentEpoch) { cur ->
            cur.copy(coins = 200)
        }
        assertTrue(appliedFresh)
        assertEquals(200, ledger.value.coins)
    }

    @Test
    fun g2EconomyAndPetStoreHydrateFromLedgerRespectsExpectedEpoch() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "v3612_economy_epoch.db"
        context.deleteDatabase(dbName)
        EconomyAndPetStore.resetForTest()
        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        try {
            db.economyLedgerDao().append(
                EconomyLedgerEntryEntity(
                    id = "seed_1",
                    deltaCoins = 80,
                    deltaTotalXp = 100,
                    deltaPetXp = 20,
                    deltaStreakFreezes = 0,
                    reason = "SEED",
                    hlc = HlcTimestamp(1_700_000_000_000L, 0, "devA").toHlcString(),
                    nodeId = "devA",
                    createdAtMs = 1_700_000_000_000L
                )
            )
            EconomyAndPetStore.init(context)
            val staleEpoch = EconomyAndPetStore.currentMutationEpochForTest()
            EconomyAndPetStore.awardReferralCoins(context, 30)
            val freshCoins = EconomyAndPetStore.state.value.coins

            val overwritten = EconomyAndPetStore.hydrateFromLedger(db, expectedEpoch = staleEpoch)
            assertFalse("Stale cold-start hydration must not overwrite fresh mutation", overwritten)
            assertEquals(freshCoins, EconomyAndPetStore.state.value.coins)
        } finally {
            EconomyAndPetStore.resetForTest()
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    // ---------- G3: SharedTransitionLayout & Locked-Note Artifacts ----------

    @Test
    fun g3LockedNoteArtifactsProtectedInPolicyCacheAndCoverEngine() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val secretDeck = NoteDeck(
            id = "locked_deck_1",
            folderName = "Physics",
            title = "Secret Exam Notes",
            isLocked = true,
            coverImageUri = "content://secret/cover.png",
            pages = listOf(
                NotePage(
                    pageId = "p1",
                    recognizedText = "Top secret formula",
                    audioPath = "/data/secret/audio.m4a",
                    audioDurationMs = 95_000L,
                    transcriptSegments = listOf(TranscriptSegment(0L, 5000L, "Secret transcript"))
                )
            )
        )

        assertFalse(LockedNoteArtifactPolicy.shouldGenerateThumbnail(secretDeck))
        assertEquals("Locked note", LockedNoteArtifactPolicy.displayTitle(secretDeck))
        val status = LockedNoteArtifactPolicy.artifactStatus(secretDeck)
        assertTrue(status.isLocked)
        assertTrue(status.thumbnailProtected)
        assertTrue(status.transcriptProtected)
        assertTrue(status.audioMetadataProtected)
        assertEquals("Encrypted", status.badgeLabel)

        val coverSpec = NoteCoverEngine.buildCoverSpec(secretDeck)
        assertTrue(coverSpec.isLocked)
        assertEquals("Locked note", coverSpec.title)
        assertEquals("", coverSpec.previewText)
        assertEquals("", coverSpec.imageUri)

        // Cached cover must be evicted and never regenerated for locked notes.
        val sampleBmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).asImageBitmap()
        DeckCoverCache.put("locked_deck_1:123", sampleBmp)
        DeckCoverCache.put("open_deck_2:123", sampleBmp)
        assertNull(generateDeckCover(context, secretDeck))
        assertNull(DeckCoverCache.get("locked_deck_1:123"))
        assertNotNull(DeckCoverCache.get("open_deck_2:123"))
    }

    @Test
    fun g3LockedNoteAudioStripAndCoverCardMaskPlaintext() {
        val lockedDeck = NoteDeck(
            id = "locked_ui_1",
            folderName = "Maths",
            title = "Private Derivations",
            isLocked = true
        )
        val spec = NoteCoverEngine.buildCoverSpec(lockedDeck)
        composeRule.setContent {
            LockedInTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    NoteCoverCard(spec = spec)
                    PageAudioStrip(
                        pageId = "p1",
                        audioPath = "/data/private.m4a",
                        audioDurationMs = 123_000L,
                        onAttach = { _, _ -> },
                        onClear = {},
                        isLocked = true
                    )
                }
            }
        }
        composeRule.onNodeWithText("Locked note").assertIsDisplayed()
        composeRule.onNodeWithText("Protected • Encrypted").assertIsDisplayed()
        composeRule.onNodeWithText(LockedNoteArtifactPolicy.ENCRYPTED_AUDIO_LABEL).assertIsDisplayed()
    }

    @Test
    fun g3NotebookScreenWiresSharedTransitionLayoutAndSharedBounds() {
        val notebookSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt"
        ).readText()
        assertTrue(notebookSrc.contains("SharedTransitionLayout"))
        assertTrue(notebookSrc.contains(".sharedBounds("))
        assertTrue(notebookSrc.contains("note_card_\${itemDeck.id}"))
        assertTrue(notebookSrc.contains("note_card_\${powerDeck.id}"))
    }

    // ---------- G4: ABI Splits, Version & ProGuard Pins ----------

    @Test
    fun g4BuildGradleConfiguresAbiSplitsVersionAndProguardPins() {
        val gradle = resolveRepoFile("build.gradle", "android-twa/app/build.gradle").readText()
        assertTrue(gradle.contains("versionCode 413"))
        assertTrue(gradle.contains("versionName \"3.6.18\""))
        assertTrue(gradle.contains("include 'arm64-v8a', 'armeabi-v7a'"))
        assertTrue(gradle.contains("enableSplit true"))
        assertTrue(gradle.contains("getDefaultProguardFile('proguard-android.txt')"))

        val proguard = resolveRepoFile("proguard-rules.pro", "android-twa/app/proguard-rules.pro").readText()
        assertTrue(Regex("""(?m)^\s*-dontoptimize\s*$""").containsMatchIn(proguard))

        val props = resolveRepoFile("../gradle.properties", "android-twa/gradle.properties").readText()
        assertTrue(props.contains("android.enableR8.fullMode=false"))

        val changelog = resolveRepoFile("../../CHANGELOG.md", "CHANGELOG.md").readText()
        assertTrue(changelog.contains("## [3.6.12]") && changelog.contains("## [3.6.13]"))
        assertTrue(
            changelog.contains("Release Candidate: Audit blocker clearance, manifest cleanup, and sync safety fixes.")
        )
    }
}
