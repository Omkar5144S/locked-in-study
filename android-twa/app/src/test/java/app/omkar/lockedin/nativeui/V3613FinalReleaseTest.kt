package app.omkar.lockedin.nativeui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import app.omkar.lockedin.core.design.VividTokens
import app.omkar.lockedin.core.design.WcagContrast
import app.omkar.lockedin.nativeui.data.SyncConflictResolver
import app.omkar.lockedin.nativeui.data.SyncEntityRecord
import app.omkar.lockedin.nativeui.data.SyncPayload
import app.omkar.lockedin.nativeui.security.LockedNoteAtRestCodec
import app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver
import app.omkar.lockedin.nativeui.sync.HlcFieldMapStore
import app.omkar.lockedin.nativeui.sync.HlcSyncWatermarkStore
import app.omkar.lockedin.nativeui.sync.HlcTimestamp
import app.omkar.lockedin.nativeui.sync.HybridLogicalClock
import app.omkar.lockedin.nativeui.sync.TombstoneGarbageCollector
import app.omkar.lockedin.nativeui.ui.settings.DataDisclosureContent
import app.omkar.lockedin.nativeui.ui.settings.DataDisclosureCopy
import app.omkar.lockedin.nativeui.ui.theme.LockedInTheme
import org.json.JSONObject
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
import java.util.Random

/**
 * v3.6.13 G1–G5 verification suite:
 * - G1: Two-device offline edit field-HLC convergence, persisted field baselines, watermark acks, GC >= 2.
 * - G2: Privacy Policy / Terms docs, Data & Storage disclosure, locked-note at-rest encryption, BYOK exclusions.
 * - G3: ActionableEmptyState and IconButton contentDescription accessibility audit + WCAG AA themes.
 * - G4: Version 3.6.13 / versionCode 408, docs updated, ABI splits intact.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w480dp-h1000dp-mdpi")
class V3613FinalReleaseTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun resolveRepoFile(relativeFromApp: String, relativeFromRoot: String): File =
        listOf(
            File(relativeFromApp),
            File("app/$relativeFromApp"),
            File(relativeFromRoot)
        ).firstOrNull { it.exists() }
            ?: error("Could not locate $relativeFromRoot from ${File(".").absolutePath}")

    private fun hlc(ms: Long, counter: Int, node: String): String =
        HlcTimestamp(ms, counter, node).toHlcString()

    private data class FieldEdit(val name: String, val value: String, val hlc: String)

    private fun recordJson(id: String, fields: Map<String, String>, hlcs: Map<String, String>, updatedAtMs: Long): String {
        val fieldHlcs = JSONObject()
        fields.forEach { (k, v) ->
            fieldHlcs.put(k, hlcs.getValue(k))
        }
        return JSONObject().apply {
            put("id", id)
            fields.forEach { (k, v) -> put(k, v) }
            put(FieldLevelLwwResolver.KEY_FIELD_HLCS, fieldHlcs)
            put(
                FieldLevelLwwResolver.KEY_UPDATED_AT_HLC,
                hlcs.values.maxWithOrNull { a, b -> HlcTimestamp.compareStrings(a, b) }.orEmpty()
            )
            put("updatedAtMs", updatedAtMs)
        }.toString()
    }

    // ---------- G1: Two-device field-level HLC convergence ----------

    @Test
    fun g1TwoDeviceOfflineEditsConvergeIdenticallyInEitherSyncOrder() {
        val baseMs = 1_700_000_000_000L
        val baseHlc = hlc(baseMs, 0, "base0001")

        // 50 deterministic randomized trials covering disjoint + overlapping offline edits.
        val rng = Random(3613L)
        repeat(50) { trial ->
            val fieldNames = listOf("title", "notes", "minutes", "subject", "tags")
            val baseFields = fieldNames.associateWith { "base_$it" }
            val baseHlcs = fieldNames.associateWith { baseHlc }

            val editedByA = fieldNames.filter { rng.nextBoolean() }.ifEmpty { listOf("title") }
            val editedByB = fieldNames.filter { rng.nextBoolean() }.ifEmpty { listOf("notes") }

            val tA = baseMs + 1_000L + rng.nextInt(5) * 100L
            val tB = baseMs + 1_000L + rng.nextInt(5) * 100L // may tie on physical time; nodeId breaks tie

            val fieldsA = baseFields.toMutableMap()
            val hlcsA = baseHlcs.toMutableMap()
            editedByA.forEachIndexed { idx, f ->
                fieldsA[f] = "A_${trial}_$f"
                hlcsA[f] = hlc(tA, idx, "devA0001")
            }
            val fieldsB = baseFields.toMutableMap()
            val hlcsB = baseHlcs.toMutableMap()
            editedByB.forEachIndexed { idx, f ->
                fieldsB[f] = "B_${trial}_$f"
                hlcsB[f] = hlc(tB, idx, "devB0002")
            }

            val recA = SyncEntityRecord(
                id = "rec-$trial",
                updatedAtMs = tA,
                payloadJson = recordJson("rec-$trial", fieldsA, hlcsA, tA)
            )
            val recB = SyncEntityRecord(
                id = "rec-$trial",
                updatedAtMs = tB,
                payloadJson = recordJson("rec-$trial", fieldsB, hlcsB, tB)
            )

            val payloadA = SyncPayload(updatedAtMs = tA, data = mapOf("sessions" to listOf(recA)))
            val payloadB = SyncPayload(updatedAtMs = tB, data = mapOf("sessions" to listOf(recB)))

            // Device A pulls B first; Device B pulls A first.
            val mergedOnA = SyncConflictResolver.merge(local = payloadA, cloud = payloadB)
            val mergedOnB = SyncConflictResolver.merge(local = payloadB, cloud = payloadA)

            val outA = mergedOnA.data.getValue("sessions").single()
            val outB = mergedOnB.data.getValue("sessions").single()
            assertEquals("Trial $trial diverged across sync orders", outB.payloadJson, outA.payloadJson)

            // Per-field LWW: higher HLC (or higher nodeId on tie) wins; disjoint edits survive.
            val merged = JSONObject(outA.payloadJson)
            for (f in fieldNames) {
                val winnerHlc = listOf(hlcsA.getValue(f), hlcsB.getValue(f))
                    .maxWithOrNull { a, b -> HlcTimestamp.compareStrings(a, b) }!!
                val expected = when {
                    hlcsA[f] == hlcsB[f] -> fieldsA[f]
                    winnerHlc == hlcsA[f] -> fieldsA[f]
                    else -> fieldsB[f]
                }
                assertEquals("Trial $trial field $f", expected, merged.getString(f))
            }
            // Re-merging converged state with either replica is idempotent (no drift on later syncs).
            val mergedAgain = SyncConflictResolver.merge(local = mergedOnA, cloud = payloadB)
            assertEquals(
                "Trial $trial not idempotent",
                outA.payloadJson,
                mergedAgain.data.getValue("sessions").single().payloadJson
            )
        }
    }

    @Test
    fun g1StampFieldsOnlyAdvancesChangedFieldsAndPersistsBaselines() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val key = HlcFieldMapStore.recordKey("sessions", "rec-1")
        val prev = mapOf("title" to "Old title", "minutes" to "30")
        val prevHlcs = mapOf(
            "title" to hlc(1_700_000_000_000L, 0, "devA0001"),
            "minutes" to hlc(1_700_000_000_000L, 0, "devA0001")
        )
        val current = JSONObject().apply {
            put("title", "New title")
            put("minutes", "30")
        }
        val clock = HybridLogicalClock("devA0001")
        val (newHlcs, newValues) = FieldLevelLwwResolver.stampFields(
            currentJson = current,
            previousValues = prev,
            previousFieldHlcs = prevHlcs,
            clock = clock,
            fallbackHlc = hlc(1_700_000_000_000L, 0, "devA0001")
        )
        assertEquals(prevHlcs.getValue("minutes"), newHlcs["minutes"])
        assertTrue(newHlcs.getValue("title") != prevHlcs.getValue("title"))
        assertEquals("New title", newValues["title"])
        assertEquals("30", newValues["minutes"])

        HlcFieldMapStore.putAll(context, mapOf(key to newHlcs))
        HlcFieldMapStore.putAllValues(context, mapOf(key to newValues))
        assertEquals(newHlcs, HlcFieldMapStore.loadAll(context)[key])
        assertEquals(newValues, HlcFieldMapStore.loadAllValues(context)[key])

        val extracted = FieldLevelLwwResolver.extractFieldValues(current)
        assertEquals(mapOf("title" to "New title", "minutes" to "30"), extracted)
    }

    @Test
    fun g1WatermarkRecordingIsMonotonicAndTombstoneGcRequiresTwoReplicaAcks() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("lockedin_hlc_sync", Context.MODE_PRIVATE).edit().clear().commit()

        val first = hlc(1_700_000_000_000L, 0, "devA0001")
        val second = hlc(1_700_000_001_000L, 0, "devB0002")
        HlcSyncWatermarkStore.recordConfirmedWatermark(context, "devA0001", first)
        HlcSyncWatermarkStore.recordConfirmedWatermark(context, "devA0001", second)
        val watermarks = HlcSyncWatermarkStore.getReplicaWatermarks(context)
        assertEquals(second, watermarks["devA0001"])
        HlcSyncWatermarkStore.recordConfirmedWatermark(context, "devB0002", first)
        assertEquals(2, HlcSyncWatermarkStore.getReplicaWatermarks(context).size)

        val nowMs = 1_800_000_000_000L
        val deletedAt = hlc(nowMs - 10L * 86_400_000L, 0, "devA0001")
        val ackA = hlc(nowMs - 1L * 86_400_000L, 0, "devA0001")
        val ackB = hlc(nowMs - 2L * 86_400_000L, 0, "devB0002")
        assertFalse(TombstoneGarbageCollector.isEligibleForPurge(deletedAt, nowMs, listOf(ackA)))
        assertNull(TombstoneGarbageCollector.computeSafeBounds(nowMs, listOf(ackA)))
        assertTrue(TombstoneGarbageCollector.isEligibleForPurge(deletedAt, nowMs, listOf(ackA, ackB)))
        assertNotNull(TombstoneGarbageCollector.computeSafeBounds(nowMs, listOf(ackA, ackB)))
        assertEquals(2, TombstoneGarbageCollector.DEFAULT_MIN_REPLICA_ACK_COUNT)
    }

    @Test
    fun g1SyncManagerPersistsFieldHlcMapsAndRecordsWatermarksAfterSuccessfulSync() {
        val manager = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/data/FirestoreSyncManager.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/FirestoreSyncManager.kt"
        ).readText()
        assertTrue(manager.contains("SyncConflictResolver.mergeRecordWithFieldLww("))
        assertTrue(manager.contains("HlcFieldMapStore.putAll(ctx, updatedFieldHlcs)"))
        assertTrue(manager.contains("HlcFieldMapStore.putAllValues(ctx, updatedFieldValues)"))
        assertTrue(manager.contains("recordConfirmedWatermark(context, replicaId, hlc)"))
        assertTrue(manager.contains("confirmedReplicaHlcs"))
        assertTrue(manager.contains("FieldLevelLwwResolver.stampFields("))
        val resolver = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/data/SyncRepository.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/SyncRepository.kt"
        ).readText()
        assertTrue(resolver.contains("FieldLevelLwwResolver.mergeJsonObjects("))
    }

    // ---------- G2: Privacy, legal, disclosure, locked-note at rest, BYOK ----------

    @Test
    fun g2PrivacyPolicyAndTermsDocsExistWithRequiredSections() {
        val privacy = resolveRepoFile("../../privacy_policy.md", "privacy_policy.md")
        val terms = resolveRepoFile("../../terms_of_service.md", "terms_of_service.md")
        assertTrue("privacy_policy.md missing", privacy.exists())
        assertTrue("terms_of_service.md missing", terms.exists())
        val p = privacy.readText()
        val t = terms.readText()
        assertTrue(p.contains("Local-first by design"))
        assertTrue(p.contains("Optional account sync"))
        assertTrue(p.contains("BYOK") || p.contains("API key"))
        assertTrue(p.contains("Your rights"))
        assertTrue(t.contains("License and acceptable use"))
        assertTrue(t.contains("Limitation of liability"))
        assertTrue(t.contains("Privacy Policy"))
        assertTrue(p.length > 1500)
        assertTrue(t.length > 1200)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val privacyAsset = context.assets.open("privacy_policy.md").bufferedReader().use { it.readText() }
        val termsAsset = context.assets.open("terms_of_service.md").bufferedReader().use { it.readText() }
        assertTrue(privacyAsset.contains("Local-first by design"))
        assertTrue(termsAsset.contains("Terms of Service"))
    }

    @Test
    fun g2DataDisclosureExactCopyAndSettingsWiring() {
        assertEquals(
            "Your notes are stored locally. If you enable account sync, data is encrypted and synced. You can export all data anytime.",
            DataDisclosureCopy.SUMMARY
        )
        val disclosure = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/settings/DataDisclosureScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/settings/DataDisclosureScreen.kt"
        ).readText()
        assertTrue(disclosure.contains("DataDisclosureCopy.SUMMARY"))
        val settings = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/settings/SettingsHub.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/settings/SettingsHub.kt"
        ).readText()
        assertTrue(settings.contains("SettingsSectionHeader(\"Privacy\""))
        assertTrue(settings.contains("Data & Storage"))
        assertTrue(settings.contains("DataDisclosureScreen("))
        assertTrue(settings.contains("PrivacyPolicyScreen("))
        assertTrue(settings.contains("TermsScreen("))

        composeRule.setContent {
            LockedInTheme {
                DataDisclosureContent()
            }
        }
        composeRule.onNodeWithText(DataDisclosureCopy.SUMMARY).assertIsDisplayed()
        composeRule.onNodeWithText("Data & Storage").assertIsDisplayed()
        composeRule.onNodeWithText(DataDisclosureCopy.LOCKED_HEADING).assertIsDisplayed()
    }

    @Test
    fun g2LockedNoteAtRestCodecSealsSensitiveArtifactsAndRedactsSearch() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LockedNoteAtRestCodec.resetForTest()
        val plaintext = JSONObject().apply {
            put("id", "locked_test")
            put("title", "Secret exam notes")
            put("recognizedText", "TOP_SECRET_FORMULA_E=mc2")
            put("transcript", "TOP_SECRET_TRANSCRIPT")
            put("audioPath", "/data/private/secret_audio.m4a")
        }.toString()
        val sealed = LockedNoteAtRestCodec.seal(context, "locked_test", plaintext)
        assertTrue(LockedNoteAtRestCodec.isLockedEnvelope(sealed))
        assertFalse(sealed.contains("TOP_SECRET_FORMULA"))
        assertFalse(sealed.contains("TOP_SECRET_TRANSCRIPT"))
        assertFalse(sealed.contains("secret_audio.m4a"))
        assertEquals(plaintext, LockedNoteAtRestCodec.open(context, sealed))

        val storage = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/rooms/NotesStorage.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/NotesStorage.kt"
        ).readText()
        assertTrue(storage.contains("LockedNoteAtRestCodec.seal(context, updated.id, json)"))
        assertTrue(storage.contains("LockedNoteAtRestCodec.open(context, raw)"))
        assertTrue(storage.contains("if (updated.isLocked)"))
        val power = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/rooms/NotesPowerStore.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/NotesPowerStore.kt"
        ).readText()
        assertTrue(power.contains("if (deck.isLocked) emptyList()"))
    }

    @Test
    fun g2ByokKeysRemainLocalAndExcludedFromBackupsAndExports() {
        val backupRules = resolveRepoFile(
            "src/main/res/xml/backup_rules.xml",
            "android-twa/app/src/main/res/xml/backup_rules.xml"
        ).readText()
        val extractionRules = resolveRepoFile(
            "src/main/res/xml/data_extraction_rules.xml",
            "android-twa/app/src/main/res/xml/data_extraction_rules.xml"
        ).readText()
        assertTrue(backupRules.contains("byok") || backupRules.contains("Byok"))
        assertTrue(extractionRules.contains("byok") || extractionRules.contains("Byok"))
        val vault = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ai/ByokVault.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ai/ByokVault.kt"
        ).readText()
        assertTrue(vault.contains("EncryptedSharedPreferences"))
        val sync = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/data/SyncRepository.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/SyncRepository.kt"
        ).readText()
        assertFalse(sync.contains("byok_api_key"))
        val privacy = resolveRepoFile("../../privacy_policy.md", "privacy_policy.md").readText()
        assertTrue(privacy.contains("never included in exports"))
    }

    // ---------- G3: Accessibility & WCAG AA ----------

    @Test
    fun g3ActionableEmptyStateUsesResumeActionAndNoIconButtonLacksDescription() {
        val stateComponents = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/state/StateComponents.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/state/StateComponents.kt"
        ).readText()
        assertTrue(stateComponents.contains("fun ActionableEmptyState("))
        val sensei = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/settings/SenseiModelSettingsScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/settings/SenseiModelSettingsScreen.kt"
        ).readText()
        assertTrue(sensei.contains("ActionableEmptyState("))
        assertTrue(sensei.contains("Download paused"))
        assertTrue(sensei.contains("Retry Download"))

        // Static accessibility audit: every IconButton must label its icon (no contentDescription = null).
        val root = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui"
        )
        val violations = mutableListOf<String>()
        root.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            val src = file.readText()
            val regex = Regex("""\b\w*IconButton\s*\(""")
            regex.findAll(src).forEach { match ->
                val openParen = src.indexOf('(', match.range.first)
                if (openParen < 0) return@forEach
                var depth = 0
                var i = openParen
                while (i < src.length) {
                    when (src[i]) {
                        '(' -> depth++
                        ')' -> {
                            depth--
                            if (depth == 0) break
                        }
                    }
                    i++
                }
                var k = i + 1
                while (k < src.length && src[k].isWhitespace()) k++
                if (k < src.length && src[k] == '{') {
                    var dep = 0
                    var e = k
                    while (e < src.length) {
                        when (src[e]) {
                            '{' -> dep++
                            '}' -> {
                                dep--
                                if (dep == 0) break
                            }
                        }
                        e++
                    }
                    val block = src.substring(k, e + 1)
                    if (Regex("""contentDescription\s*=\s*null""").containsMatchIn(block)) {
                        val line = src.substring(0, match.range.first).count { it == '\n' } + 1
                        violations.add("${file.name}:$line")
                    }
                }
            }
        }
        assertTrue("Icon-only buttons missing contentDescription: $violations", violations.isEmpty())

        // SharedTransitionLayout + non-destructive Focus Mode chrome fade remain wired.
        val notebook = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt"
        ).readText()
        assertTrue(notebook.contains("SharedTransitionLayout"))
        assertTrue(notebook.contains(".sharedBounds("))
        val chrome = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/DockableActiveToolMenu.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/DockableActiveToolMenu.kt"
        ).readText()
        assertTrue(chrome.contains("graphicsLayer { this.alpha = alpha }"))
    }

    @Test
    fun g3AllLightAndDarkThemesMeetWcagAaForPrimaryAndSecondaryText() {
        val themes = listOf(
            "VividDark" to VividTokens.Dark,
            "VividLight" to VividTokens.Light,
            "ObsidianTeal" to VividTokens.ObsidianTeal,
            "WarmEmber" to VividTokens.WarmEmber,
            "NordicSlate" to VividTokens.NordicSlate,
            "VioletFocus" to VividTokens.VioletFocus,
            "DaybreakPaper" to VividTokens.DaybreakPaper,
            "CleanSlate" to VividTokens.CleanSlate
        )
        themes.forEach { (name, spec) ->
            assertTrue("$name primary text below 4.5:1", WcagContrast.meetsWcagAA(spec.textPrimary, spec.background))
            assertTrue("$name secondary text below 4.5:1", WcagContrast.meetsWcagAA(spec.textSecondary, spec.background))
            assertTrue("$name surface text below 4.5:1", WcagContrast.meetsWcagAA(spec.textPrimary, spec.elevation))
        }
    }

    // ---------- G4: Version, docs, ABI splits ----------

    @Test
    fun g4VersionDocsAndAbiSplitsAreAligned() {
        val gradle = resolveRepoFile("build.gradle", "android-twa/app/build.gradle").readText()
        assertTrue(gradle.contains("versionCode 416"))
        assertTrue(gradle.contains("versionName \"3.6.21\""))
        assertTrue(gradle.contains("include 'arm64-v8a', 'armeabi-v7a'"))
        assertTrue(gradle.contains("enableSplit true"))
        assertTrue(gradle.contains("getDefaultProguardFile('proguard-android.txt')"))

        val proguard = resolveRepoFile("proguard-rules.pro", "android-twa/app/proguard-rules.pro").readText()
        assertTrue(Regex("""(?m)^\s*-dontoptimize\s*$""").containsMatchIn(proguard))
        val props = resolveRepoFile("../gradle.properties", "android-twa/gradle.properties").readText()
        assertTrue(props.contains("android.enableR8.fullMode=false"))

        val changelog = resolveRepoFile("../../CHANGELOG.md", "CHANGELOG.md").readText()
        assertTrue(changelog.contains("## [3.6.13]"))
        assertTrue(changelog.contains("versionCode 408"))

        val readme = resolveRepoFile("../../README.md", "README.md").readText()
        assertTrue(readme.contains("## Installation"))
        assertTrue(readme.contains("## Privacy"))
        assertTrue(readme.contains("## License"))
    }
}
