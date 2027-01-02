package app.omkar.lockedin.nativeui

import app.omkar.lockedin.nativeui.data.DriveSyncStatusKind
import app.omkar.lockedin.nativeui.data.DriveSyncUiState
import app.omkar.lockedin.nativeui.data.FirestoreSyncManager
import app.omkar.lockedin.nativeui.data.SyncEntityRecord
import app.omkar.lockedin.nativeui.data.SyncRunResult
import app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver
import app.omkar.lockedin.nativeui.sync.HlcTimestamp
import app.omkar.lockedin.nativeui.ui.settings.CloudSyncStatusCopy
import app.omkar.lockedin.nativeui.ui.settings.DataDisclosureCopy
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v3.6.17 pure-JVM deterministic verification suite:
 * - G1: Watermark guarantees, FieldLevelLwwResolver.mergeJsonObjects on pull path, sync status copy.
 * - G2: Privacy Policy, Terms of Service, Data Disclosure & Export All Data wired in Settings.
 * - G3: CI retry mechanism for transient Maven HTTP 429s + hapticClickable migration in 5 UI files.
 * - G5: Version 3.6.17 / versionCode 412, CHANGELOG entry & ProGuard pins untouched.
 */
class V3617SyncPrivacyCiA11yTest {

    private fun resolveRepoFile(relativeFromApp: String, relativeFromRoot: String): File = listOf(
        File(relativeFromApp),
        File("app/$relativeFromApp"),
        File(relativeFromRoot)
    ).firstOrNull { it.exists() }
        ?: error("Could not locate $relativeFromRoot from ${File(".").absolutePath}")

    private fun hlc(ms: Long, counter: Int, node: String): String =
        HlcTimestamp(ms, counter, node).toHlcString()

    private fun makeHlcRecord(
        id: String,
        fields: Map<String, String>,
        fieldHlcs: Map<String, String>,
        updatedAtMs: Long
    ): SyncEntityRecord {
        val hlcObj = JSONObject().apply {
            fieldHlcs.forEach { (k, v) -> put(k, v) }
        }
        val json = JSONObject().apply {
            put("id", id)
            fields.forEach { (k, v) -> put(k, v) }
            put(FieldLevelLwwResolver.KEY_FIELD_HLCS, hlcObj)
            put(
                FieldLevelLwwResolver.KEY_UPDATED_AT_HLC,
                fieldHlcs.values.maxWithOrNull { a, b -> HlcTimestamp.compareStrings(a, b) }.orEmpty()
            )
            put("updatedAtMs", updatedAtMs)
        }
        return SyncEntityRecord(id = id, updatedAtMs = updatedAtMs, payloadJson = json.toString())
    }

    @Test
    fun g1SyncManagerGuaranteesWatermarksAndPullPathFieldLwwMerge() {
        val src = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/data/FirestoreSyncManager.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/FirestoreSyncManager.kt"
        ).readText()

        assertTrue(src.contains("HlcSyncWatermarkStore"))
        assertTrue(src.contains(".recordConfirmedWatermark(context, replicaId, hlc)"))
        assertTrue(src.contains(".recordConfirmedWatermark(context, nodeId, localWatermark)"))
        assertTrue(src.contains("recordConfirmedReplicaWatermarks(ctx, mergedReplicaHlcs, now)"))
        assertTrue(src.contains("recordConfirmedReplicaWatermarks(ctx, pullWatermarks, now)"))
        assertTrue(src.contains("confirmedReplicaHlcs = restoredWatermarks"))
        assertTrue(src.contains("FieldLevelLwwResolver.mergeJsonObjects("))
        assertTrue(src.contains("mergePulledRecordWithFieldLww("))
        assertTrue(src.contains("HlcSyncWatermarkStore.getReplicaWatermarks(context).values.maxOrNull()"))

        // Pull-path LWW behavior: disjoint edits survive and converge identically in either order.
        val baseHlc = hlc(1_700_000_000_000L, 0, "base0001")
        val aTitleHlc = hlc(1_700_000_005_000L, 0, "devA0001")
        val bNotesHlc = hlc(1_700_000_006_000L, 0, "devB0002")

        val devA = makeHlcRecord(
            id = "note-1",
            fields = mapOf("title" to "Title from A", "notes" to "Base notes"),
            fieldHlcs = mapOf("title" to aTitleHlc, "notes" to baseHlc),
            updatedAtMs = 1_700_000_005_000L
        )
        val devB = makeHlcRecord(
            id = "note-1",
            fields = mapOf("title" to "Base title", "notes" to "Notes from B"),
            fieldHlcs = mapOf("title" to baseHlc, "notes" to bNotesHlc),
            updatedAtMs = 1_700_000_006_000L
        )

        val mergedOnA = FirestoreSyncManager.mergePulledRecordWithFieldLww(devA, devB)
        val mergedOnB = FirestoreSyncManager.mergePulledRecordWithFieldLww(devB, devA)
        assertNotNull(mergedOnA)
        assertNotNull(mergedOnB)
        val jsonA = JSONObject(mergedOnA!!.payloadJson)
        val jsonB = JSONObject(mergedOnB!!.payloadJson)
        assertEquals("Title from A", jsonA.getString("title"))
        assertEquals("Notes from B", jsonA.getString("notes"))
        assertEquals(jsonA.getString("title"), jsonB.getString("title"))
        assertEquals(jsonA.getString("notes"), jsonB.getString("notes"))

        // Legacy records without HLC metadata stay on legacy fallback.
        val legacyA = SyncEntityRecord("old", 10L, """{"id":"old","title":"A"}""")
        val legacyB = SyncEntityRecord("old", 20L, """{"id":"old","title":"B"}""")
        assertNull(FirestoreSyncManager.mergePulledRecordWithFieldLww(legacyA, legacyB))
    }

    @Test
    fun g1SyncStatusDistinguishesLocalOnlyPendingOfflineAndSyncedToCloud() {
        val now = 1_700_000_120_000L
        val authErr = FirestoreSyncManager.resolveSyncStatusDisplay(
            firebaseUid = "",
            isGuest = true,
            isSyncing = false,
            latestRunFailed = false,
            lastRun = SyncRunResult(),
            isOnline = true,
            lastSyncAtMs = now,
            localModifiedAtMs = now,
            nowMs = now
        )
        assertEquals(DriveSyncStatusKind.ERROR, authErr.first)
        assertEquals(FirestoreSyncManager.FIREBASE_AUTH_REQUIRED_MESSAGE, authErr.second)

        val offline = FirestoreSyncManager.resolveSyncStatusDisplay(
            firebaseUid = "uid1",
            isGuest = false,
            isSyncing = false,
            latestRunFailed = false,
            lastRun = SyncRunResult(),
            isOnline = false,
            lastSyncAtMs = now - 60_000L,
            localModifiedAtMs = now,
            nowMs = now
        )
        assertEquals(DriveSyncStatusKind.OFFLINE, offline.first)
        assertEquals("Offline · Saved locally", offline.second)

        val pending = FirestoreSyncManager.resolveSyncStatusDisplay(
            firebaseUid = "uid1",
            isGuest = false,
            isSyncing = false,
            latestRunFailed = false,
            lastRun = SyncRunResult(),
            isOnline = true,
            lastSyncAtMs = now - 60_000L,
            localModifiedAtMs = now,
            nowMs = now
        )
        assertEquals(DriveSyncStatusKind.IDLE, pending.first)
        assertEquals("Pending... · Saved locally", pending.second)

        val synced = FirestoreSyncManager.resolveSyncStatusDisplay(
            firebaseUid = "uid1",
            isGuest = false,
            isSyncing = false,
            latestRunFailed = false,
            lastRun = SyncRunResult(),
            isOnline = true,
            lastSyncAtMs = now - 5_000L,
            localModifiedAtMs = now - 10_000L,
            nowMs = now
        )
        assertEquals(DriveSyncStatusKind.SYNCED, synced.first)
        assertTrue(synced.second.startsWith("Synced to Cloud · "))

        assertEquals(
            "Saved Locally · Sign in to sync",
            CloudSyncStatusCopy.badgeLabel(DriveSyncUiState(kind = DriveSyncStatusKind.NOT_SIGNED_IN))
        )
        assertEquals(
            "Pending... · Saved Locally",
            CloudSyncStatusCopy.badgeLabel(
                DriveSyncUiState(
                    kind = DriveSyncStatusKind.IDLE,
                    lastSyncAtMs = 100L,
                    localModifiedAtMs = 200L
                )
            )
        )
        assertEquals(
            "Synced to Cloud",
            CloudSyncStatusCopy.badgeLabel(
                DriveSyncUiState(
                    kind = DriveSyncStatusKind.SYNCED,
                    lastSyncAtMs = 200L,
                    localModifiedAtMs = 100L
                )
            )
        )

        val dialogSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/settings/CloudSyncDialog.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/settings/CloudSyncDialog.kt"
        ).readText()
        assertTrue(dialogSrc.contains("Last Synced:"))
        assertTrue(dialogSrc.contains("CloudSyncStatusCopy.badgeLabel(state)"))
        assertTrue(dialogSrc.contains("Single-user local mode active"))
    }

    @Test
    fun g2PrivacyTermsAndDataDisclosureWiredInSettings() {
        val settingsSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/settings/SettingsHub.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/settings/SettingsHub.kt"
        ).readText()
        assertTrue(settingsSrc.contains("SettingsRow(\"Privacy Policy\""))
        assertTrue(settingsSrc.contains("SettingsRow(\"Terms of Service\""))
        assertTrue(settingsSrc.contains("SettingsRow(\"Data & Storage\""))
        assertTrue(settingsSrc.contains("PrivacyPolicyScreen("))
        assertTrue(settingsSrc.contains("TermsScreen("))
        assertTrue(settingsSrc.contains("DataDisclosureScreen("))
        assertTrue(settingsSrc.contains("onExportAllData ="))
        assertFalse(settingsSrc.contains("\"Terms of Use\""))

        val disclosureSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/settings/DataDisclosureScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/settings/DataDisclosureScreen.kt"
        ).readText()
        assertEquals(
            "Your notes are stored locally. If you enable account sync, data is encrypted and synced. You can export all data anytime.",
            DataDisclosureCopy.SUMMARY
        )
        assertEquals("Export All Data", DataDisclosureCopy.EXPORT_ALL_BUTTON)
        assertTrue(disclosureSrc.contains("DataDisclosureCopy.EXPORT_ALL_BUTTON"))
        assertTrue(disclosureSrc.contains("onExportAllData"))

        val privacySrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/settings/PrivacyPolicyScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/settings/PrivacyPolicyScreen.kt"
        ).readText()
        val termsSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/settings/TermsScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/settings/TermsScreen.kt"
        ).readText()
        assertTrue(privacySrc.contains("privacy_policy.md"))
        assertTrue(termsSrc.contains("terms_of_service.md"))

        assertTrue(resolveRepoFile("../../docs/PRIVACY_POLICY.md", "docs/PRIVACY_POLICY.md").exists())
        assertTrue(resolveRepoFile("../../docs/TERMS_OF_SERVICE.md", "docs/TERMS_OF_SERVICE.md").exists())

        val mainSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt"
        ).readText()
        assertTrue(mainSrc.contains("onOpenData ="))
    }

    @Test
    fun g3CiWorkflowIncludesDependencyRetryMechanism() {
        val workflow = resolveRepoFile(
            "../../.github/workflows/android-unit-tests.yml",
            ".github/workflows/android-unit-tests.yml"
        ).readText()
        assertTrue(workflow.contains("Resolve dependencies (with retry)"))
        assertTrue(workflow.contains("Resolve lint dependencies (with retry)"))
        assertTrue(workflow.contains("debugUnitTestRuntimeClasspath"))
        assertTrue(workflow.contains("debugRuntimeClasspath"))
        assertTrue(workflow.contains("MAX_ATTEMPTS=3"))
        assertTrue(workflow.contains("--max-workers=2"))
        assertTrue(workflow.contains("nativeruntime-dist-compat"))
        assertTrue(workflow.contains("429"))
        assertTrue(workflow.contains("sleep \"\$BACKOFF\""))
    }

    @Test
    fun g3RemainingHapticClickableTargetsMigratedToSemanticControls() {
        val files = listOf(
            "ui/home/FocusHomeScreen.kt",
            "ui/home/TodayCommandCenter.kt",
            "ui/profile/ProfileSheet.kt",
            "ui/notebook/NotebookEditorChrome.kt",
            "ui/rooms/RoomsActiveRoom.kt"
        )
        for (rel in files) {
            val file = resolveRepoFile(
                "src/main/java/app/omkar/lockedin/nativeui/$rel",
                "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/$rel"
            )
            val src = file.readText()
            assertFalse("${file.name} still references hapticClickable", src.contains("hapticClickable"))
            assertTrue("${file.name} missing semantic clickable", src.contains(".clickable("))
            assertTrue("${file.name} missing semantics block", src.contains(".semantics {"))
            assertTrue("${file.name} missing Role.Button", src.contains("Role.Button"))
        }
    }

    @Test
    fun g5VersionChangelogAndProguardPinsAligned() {
        val gradle = resolveRepoFile("build.gradle", "android-twa/app/build.gradle").readText()
        assertTrue(gradle.contains("versionCode 416"))
        assertTrue(gradle.contains("versionName \"3.6.21\""))
        assertTrue(gradle.contains("getDefaultProguardFile('proguard-android.txt')"))

        val proguard = resolveRepoFile("proguard-rules.pro", "android-twa/app/proguard-rules.pro").readText()
        assertTrue(Regex("""(?m)^\s*-dontoptimize\s*$""").containsMatchIn(proguard))

        val props = resolveRepoFile("../gradle.properties", "android-twa/gradle.properties").readText()
        assertTrue(props.contains("android.enableR8.fullMode=false"))

        val changelog = resolveRepoFile("../../CHANGELOG.md", "CHANGELOG.md").readText()
        assertTrue(changelog.contains("## [3.6.17]"))
        assertTrue(
            changelog.contains(
                "v3.6.17: Account sync convergence fix, privacy UI integration, CI retry hardening, and accessibility cleanup."
            )
        )
    }
}
