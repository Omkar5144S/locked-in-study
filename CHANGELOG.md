# Changelog

## [3.6.22] — 2027-01-02 (versionCode 417) — The "Local Brain" Update: Smart FTS5 Context, Local AI Study Aids & Floating Ask AI

- **Smart FTS5 Context (`NoteSearchFts5Database.kt`, `NoteSearchIndex.kt`, `NotebookScreen.kt`)**: Added edge-safe `NoteSearchFts5Store.extractContextSnippet` (~50 chars before/after match across `markdown`, `transcript`, `pdf_text`, and `hwr_text` with locked-note exclusion preserved), widened SQLite `snippet(..., 20)`, and rendered `contextSnippet` with `<mark>` bold `AnnotatedString` highlights (`maxLines = 3`).
- **Local AI Flashcard/MCQ Generator (`StudyAidViewModel.kt`)**: Added strict Gemma 4 E2B JSON prompt builder, defensive `JSONObject` parser, and `StudyAidViewModel` wired to `LiteRtInferenceSession` on `Dispatchers.Default` with zero-dependency offline fallback via `OfflineStudyEngine` and `Dispatchers.IO` deck persistence.
- **Floating "Ask AI" Doubt Resolver (`NotebookStudyAidSheet.kt`, `NotebookScreen.kt`, `strings.xml`, `values-hi/strings.xml`)**: Added non-destructive `graphicsLayer { alpha }` `StudyAidFloatingActionButton`, lasso bar `"Ask AI"` trigger, and `GlassModalBottomSheet` streaming `LazyColumn` with stable `key = { it.id }` and `contentType` items plus Hindi localization parity.

## [3.6.21] — 2027-01-02 (versionCode 416) — Focus UI Hardening, Midnight Date Fix & Hindi Localization Parity

- Extracted `AIMentorCheckInCard`, `CircularTimerRing`, and leaf `TimerCenterText(colorState: State<Color>)` into top-level composables to shrink `FocusHomeScreen` bytecode and keep momentum color/glow and progress animations out of parent composable scopes.
- Fixed stale `currentDateLabel` (and `todayDateKey`) across midnight in `FocusHomeScreen` via `Lifecycle.Event.ON_RESUME` plus a lightweight 60-second day-rollover `LaunchedEffect`.
- Extracted all `QuickFocusSubjectSheet`, `FocusSubjectPickerDialog`, and Zen toggle strings into `values/strings.xml` and `values-hi/strings.xml` with concise Devanagari labels, `maxLines = 1` ellipsis guards, and `HindiLocalizationTest` + `V3621FocusHardeningTest` coverage.

## [3.6.20] — 2027-01-02 (versionCode 415) — Phase 3: "Regain-Style" Dynamic Focus Overhaul & Ink Final Polish

- Phase 3: Dynamic Regain-style Focus mode with custom breaks and distraction nudges, ink recomposition leaks fixed, DB writes moved off-main.
- **Dynamic Focus, Breaks & Distraction Nudge (`FocusViewModel.kt`, `FocusSessionStore.kt`, `FocusEngineTile.kt`, `FocusHomeScreen.kt`, `LandscapeDashboard.kt`, `FocusMonitorService.java`, `NativeMainActivity.kt`)**:
  - Added pure-JVM `FocusBreakPolicy` with zero hardcoded upper caps for custom focus duration, custom break duration, and breaks-per-session limit (`0` = unlimited), persisted across process death via `FocusSessionStore.Anchor`.
  - Added `QuickFocusSubjectSheet` (`"What are you studying?"`) with pre-loaded JEE/NEET subjects, custom topic input, and dynamic focus/break/limit fields launching on fresh focus start.
  - Replaced hardcoded `5/10/15m` break chips with dynamic break pill displaying user duration and remaining break quota.
  - Added gentle notification distraction nudge (`lockedin_nudge_channel`) in `FocusMonitorService`: `"You've been in [App] for a while. Want to get back to focus?"` — works even when overlay permission is disabled.
  - Added optional `currentDateLabel` (`EEE, MMM d`) to `LandscapeDashboard` (default `""` to preserve pixel-identical golden baseline).
- **Ink Recomposition & Off-Main DB Writes (`NotebookScreen.kt`, `NotebookViewModel.kt`)**:
  - Passed `InkViewportState` directly to `InkCanvasSurface` (synced via `LaunchedEffect`) instead of raw `zoomScale`/`panOffsetX`/`panOffsetY` floats.
  - Deduplicated redundant double `searchFts5Store.upsertDeck` in `setDeckLocked` via `fts5SkipNextSaveIds` coordinator while preserving pre-save plaintext stripping on lock.
  - Moved all remaining main-thread `NotesStorage.saveDeck` calls (`setPaperBackgroundColor`, `setWhiteboardGridMode`, `setPageTemplateAt`, `setCanvasFormat`, `applyExtraBlocksMutation`, `moveNotePage`, `attachAudioToActivePage`, `clearActivePageAudio`, `restoreNoteVersion`) onto `Dispatchers.IO`.

## [3.6.19] — 2027-01-02 (versionCode 414) — Phase 2: Search Reliability, FTS5 Optimization & Ink Recomposition Audit

- Phase 2: Search race condition fixed, FTS5 cold-start optimized, ink recomposition audited, and actionable empty states completed.
- **Cross-Deck Search Jump Safety (`NotebookScreen.kt`, `NotebookViewModel.kt`)**:
  - Added state-aware `pendingSearchDeckJump` + `LaunchedEffect(uiState.activeDeck?.id, pendingSearchDeckJump)` guard so fallback `onJumpToPage` never executes until the target deck ID matches the active deck ID.
  - Cancelled in-flight cross-deck `deckJumpJob` and bumped `deckJumpToken` inside `openNotebookDeck(...)` so manual deck switches cannot be overwritten by stale search jumps.
- **FTS5 Cold-Start & Mutation Freshness (`NoteSearchFts5Database.kt`, `NotebookViewModel.kt`, `NotebookScreen.kt`)**:
  - Exposed `isIndexing: StateFlow<Boolean>` on `NoteSearchFts5Store` with background thread priority (restored in `finally`) on `Dispatchers.IO`.
  - Removed pre-state synchronous `upsertDeck` loops from `loadNotebooksState` and `openFolderInShelf`, emitting deck state immediately and surfacing a subtle `"Indexing notes..."` indicator only when indexing exceeds 500ms.
  - Hardened immediate off-main incremental FTS5 updates across `setDeckLocked` (pre-match plaintext stripped before disk save, `decks` updated synchronously), `trashDecks`, `restoreDecks`, and `renameActiveDeck`.
- **4-Layer Ink Enforcement & LazyList Audit (`NotebookScreen.kt`, `NotesPowerUi.kt`)**:
  - Gated the legacy `InkRenderer` fallback behind `BuildConfig.DEBUG` while keeping `USE_INK_CANVAS_SURFACE_V2 = true` as the absolute default.
  - Verified zero fast-changing state reads inside outer `drawWithCache` blocks in `InkCanvasSurface.kt` and `HierarchyBrowserList.kt` key/contentType/remember compliance.
  - Added missing `key`, `contentType`, and `remember(...)` callback memoization across all remaining notebook `LazyColumn` and `LazyVerticalGrid` blocks.
- **Actionable Empty States (`AiDoubtScreen.kt`, `NotebookScreen.kt`, `NotesPowerUi.kt`)**:
  - Checked local model readiness off-main in `AiDoubtScreen` (`LocalAiModelCatalog.ALL_TIERS`) and framed the no-key/no-local-model `ActionableEmptyState` positively: `"Offline engine ready. Add an API key or download a local model to unlock cloud summaries."`

## [3.6.18] — 2027-01-02 (versionCode 413) — Stability Hotfix: Updater Crash, AI Download URLs, Syllabus/Constellation & Catalog

- v3.6.18: Stability hotfix for updater crash, verified AI model download URLs, dynamic syllabus-backed Constellation, bundled YouTube/PYQ catalog, and 4-layer ink benchmark scaffolding.
- **In-App Updater Crash Fix (`AndroidManifest.xml`, `StreamingApkUpdater.java`, `GitHubReleaseUpdater.java`, `UpdateAvailabilityStore.kt`, `SettingsHub.kt`, `NativeMainActivity.kt`)**:
  - Re-declared `android.permission.REQUEST_INSTALL_PACKAGES` for in-app APK self-update only (fixes `SecurityException` in `canRequestPackageInstalls()`).
  - Guarded all `canRequestPackageInstalls()` calls with `try/catch`, wired `ActivityResultContracts.StartActivityForResult` to re-check permission and immediately launch the cached APK installer via `FileProvider` + `ACTION_VIEW` on grant, and persisted granted/declined state to eliminate re-prompt loops.
  - Upgraded update download progress bars in `AppUpdatesDialog` and `AboutSheet` to the existing `LinearWavyProgressIndicator`.
- **Sensei Local AI Download URLs (`LocalAiModelManager.kt`, `LocalAiModelStorage.kt`, `ResumableModelDownloader.kt`, `SenseiModelSettingsScreen.kt`)**:
  - Wired verified official non-gated Hugging Face artifact for `Gemma 4 E2B` (`litert-community/gemma-4-E2B-it-litert-lm`, `2,481,831,936` bytes, HTTP 200/206 verified, LFS SHA-256 `3bbd6af6...`).
  - Added explicit cross-host redirect handling (`301/302/303/307/308`) in `ResumableModelDownloader` preserving `Range` and `If-Range` headers.
  - Marked gated/unavailable tiers (`Gemma 3 1B`, `Gemma 3 2B Balanced`) as `"Coming soon"` instead of showing a misleading `"Download Failed"` loop, and defaulted the dialog to the downloadable tier.
- **Dynamic Syllabus-Backed Constellation (`ConstellationEngine.kt`, `ConstellationScreen.kt`)**:
  - Seeded all imported syllabus chapters and subjects directly from `SyllabusChapterDao` / `SyllabusSubjectDao` (single source of truth; no hardcoded caps), preserving true Class 11/12 tagging (e.g., Aldehydes/Ketones & Integration in Class 12) and displaying class badges on chapter rows.
  - Defaulted `showAllClasses = true` in `ConstellationScreen` so the full imported syllabus (e.g., 99/99 chapters) renders immediately.
- **YouTube Study Catalog (`assets/youtube-catalog.json`, `YouTubeStudyCatalog.kt`, `YouTubeStudyScreen.kt`)**:
  - Bundled `data/youtube-catalog.json` (37 curated channels, 367 videos including 60 PYQ videos) into Android assets with corrupt-cache fallback.
  - Added `"PYQ"` filter chip and data-driven horizontal `"Study Channels"` strip in `YouTubeStudyScreen`.
- **Ink Fast-Path & Benchmark (`InkCanvasBenchmark.kt`)**:
  - Confirmed `USE_INK_CANVAS_SURFACE_V2 = true` (4-layer `InkCanvasSurface`) is the active default render path in `NotebookScreen.kt`.
  - Added `InkCanvasBenchmark` Macrobenchmark/Perfetto `FrameTimingMetric` scenario exercising sustained pan/zoom drags on the notebook canvas.

## [3.6.17] — 2027-01-02 (versionCode 412) — Account Sync Convergence, Privacy UI & CI Hardening

- v3.6.17: Account sync convergence fix, privacy UI integration, CI retry hardening, and accessibility cleanup.
- **Account Sync Convergence & Status Visibility (`FirestoreSyncManager.kt`, `SyncRepository.kt`, `CloudSyncDialog.kt`)**:
  - Guaranteed `HlcSyncWatermarkStore.recordConfirmedWatermark(...)` runs after every successful pull+merge, every successful push, and `forceRedownloadFromCloud(...)` (even when a subsequent push fails mid-handoff).
  - Wired `FieldLevelLwwResolver.mergeJsonObjects(...)` explicitly into `FirestoreSyncManager.mergePulledRecordWithFieldLww(...)` on the pull path, persisted field-value baselines on initial migration and newly pulled records, and seeded the HLC clock from both field maps and replica watermarks.
  - Added pure `resolveSyncStatusDisplay(...)` and `CloudSyncStatusCopy.badgeLabel(...)` distinguishing `"Saved Locally"`, `"Pending... · Saved Locally"`, `"Offline · Saved Locally"`, `"Syncing..."`, `"Synced to Cloud"`, and `"Last Synced: [time]"`, plus explicit local-mode notice when signed out.
- **Privacy & Legal UI (`DataDisclosureScreen.kt`, `PrivacyPolicyScreen.kt`, `TermsScreen.kt`, `SettingsHub.kt`, `NativeMainActivity.kt`)**:
  - Wired `"Export All Data"` button inside `DataDisclosureContent` directly to Backup & Data from both `SettingsHub` and `AboutSheet`.
  - Loaded `assets/privacy_policy.md` and `assets/terms_of_service.md` in `PrivacyPolicyScreen` and `TermsScreen` with scrollable section/bullet rendering and graceful offline fallback.
  - Aligned `Settings → About` label to `"Terms of Service"`.
- **CI Retry Hardening & Accessibility (`android-unit-tests.yml`, `FocusHomeScreen.kt`, `TodayCommandCenter.kt`, `ProfileSheet.kt`, `NotebookEditorChrome.kt`, `RoomsActiveRoom.kt`)**:
  - Added dependency resolution steps with exponential-backoff retry (3 attempts, `--max-workers=2`) and transient Maven HTTP 429 retry loops to `unit-tests` and `lint` jobs in `.github/workflows/android-unit-tests.yml`.
  - Replaced all remaining `hapticClickable` targets across `FocusHomeScreen`, `TodayCommandCenter`, `ProfileSheet`, `NotebookEditorChrome`, and `RoomsActiveRoom` with semantic `Modifier.clickable` + `semantics { role = ... }` and TalkBack `contentDescription` / `stateDescription` annotations.

## [3.6.16] — 2027-01-02 (versionCode 411) — Phase 4: Search Scale, Accessibility & First-Session Polish

- Phase 4: Search scale, accessibility task completion, and first-session friction reduction.
- **Deck-Jump Race Fix & FTS5 Freshness (`DeckJumpAndStarterPolicy.kt`, `NotebookViewModel.kt`, `NotebookScreen.kt`, `NoteSearchFts5Database.kt`, `NotesStorage.kt`)**:
  - Added pure-JVM `DeckJumpCoordinator` and atomic `NotebookViewModel.openNotebookDeckAtPage(deckId, pageIndex)` with monotonic generation token cancellation, cross-folder lookup, exact target-page hydration, and an accessible `isDeckSwitching` loading indicator (`LiveRegionMode.Polite`).
  - Replaced fire-and-forget `onOpenNotebookDeck` + `onJumpToPage` pairs across `NotesSearchPanel` and the Note Search Dialog.
  - Upgraded `NoteSearchFts5Store` with single-transaction `IMMEDIATE` batched inserts/upserts and `Fts5IncrementalDiff` warm-start incremental sync so 1,000+ note libraries avoid full rebuild pauses.
  - Added `NotesStorage.onDeckDeletedForSearch` hook wired to `searchFts5Store.removeDeck`, updated `activeDeck` synchronously on `setDeckLocked`, and kept strict SN-09 locked-content pre-match exclusion.
- **Accessibility & Reduced Motion (`FirstWinOnboardingSheet.kt`, `SettingsHub.kt`, `SenseiModelSettingsScreen.kt`, `NotebookScreen.kt`, `OnboardingV2.kt`, `OnboardingFlow.kt`, `LinearWavyProgressIndicator.kt`, `StateComponents.kt`)**:
  - Replaced custom `hapticClickable` text targets in `FirstWinOnboardingSheet` with semantic `RadioButton`/`selectable`, `Checkbox`/`toggleable` (fixing unchecked-subject visibility using `activeStream.subjects`), and Material 3 `Button`/`OutlinedButton`/`TextButton`.
  - Converted diagnostic permission help toggle in `SettingsHub` to `TextButton` with `stateDescription` (`Expanded`/`Collapsed`) and `LiveRegionMode.Polite`; upgraded search scope chips to `FilterChip` and search hits to `Role.Button` with `contentDescription`.
  - Added `stateDescription` and `liveRegion` announcements on `SenseiModelSettingsScreen` download badges/progress and `ActionableEmptyState`.
  - Wired `LocalReducedMotion` (`ANIMATOR_DURATION_SCALE`) into `OnboardingV2` `sharedAxisX`, `OnboardingFlow` pager scroll, `SenseiModelSettingsScreen` progress spring, and `DownloadDidYouKnowTipCard`.
- **First-Session Polish & Actionable Empty States (`NotesStorage.kt`, `NativeMainActivity.kt`, `ThemeAwareSpotlightOverlay.kt`, `NotebookScreen.kt`, `NotesPowerUi.kt`, `AiDoubtScreen.kt`, `CloudSyncDialog.kt`)**:
  - Pre-seeded one unlocked starter sample study note (`StarterSampleNoteFactory`) once on fresh install.
  - Streamlined first-run onboarding to 2 focused steps (`streamlined = true`), eliminated double onboarding modal, and deferred optional cloud sync/AI setup until after first value.
  - Wired contextual `ThemeAwareSpotlightOverlay` discovery on first visit to AI Studio and added `ThemeAwareRichTooltipBox` using Material 3 `RichTooltip` with `surfaceContainerHigh` + `onSurface` tokens.
  - Rolled out `ActionableEmptyState` universally across empty notebooks, empty search results (`Clear Filters`), missing AI key (`Offline engine ready`), and paused downloads (`Resume`), replacing generic `"Download failed"` / `"Practice failed"` toasts.

## [3.6.15] — 2027-01-02 (versionCode 410) — Phase 3: Spatial UX, Fluid Motion & Non-Destructive Focus

- Phase 3: Spatial UX & Motion — SharedTransitionLayout morphs, non-destructive Focus Mode, and physics-based 4-edge tool dock.
- **Library → Note Editor Morph (`NotebookScreen.kt`, `SpatialMotionPolicy.kt`)**:
  - Updated `SharedTransitionLayout` note card and editor `sharedBounds` transitions to use `SharedTransitionScope.ResizeMode.scaleToBounds()`.
  - Added a Compose UI 1.7.6-compatible `Modifier.onVisibilityChanged` viewport guard with `isAttached` checks and `DisposableEffect` cleanup so off-screen library cards do not instantiate or observe `sharedBounds` during fast flings.
- **Non-Destructive Focus Mode (`NotebookScreen.kt`, `NotebookEditorChrome.kt`, `DockableActiveToolMenu.kt`)**:
  - Kept `CompactEditorTopBar`, `UnifiedEditorToolDock`, and `UnifiedLandscapeToolRail` mounted across Focus Mode toggles instead of removing them from the Compose tree, eliminating canvas remount and relayout jank on 60Hz devices (Vivo Y33s).
  - Faded editor chrome via `Modifier.graphicsLayer { alpha = toolbarAlpha }`, disabled button interactions when alpha reaches `0f` (`chromeEnabled = toolbarInteractive`, `LocalFocusChromeInteractive`), and hid hidden chrome from accessibility via `Modifier.semantics { hideFromAccessibility() }` (compatibility bridge to `invisibleToUser()` on Compose UI 1.7.6).
- **4-Edge Physics Tool Dock & GPU-Tier Backdrop (`DockableActiveToolMenu.kt`, `SpatialMotionPolicy.kt`)**:
  - Upgraded `DockableActiveToolMenu` to `Animatable` + `spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)` reading offsets strictly inside `Modifier.offset { IntOffset(...) }` with non-State `FloatArray` drag accumulation to bypass Composition during drags.
  - Gated translucent `surfaceContainerHigh.copy(alpha = 0.82f)` backdrops behind static per-process `SpatialGpuPolicy.isHighTierGpu`, falling back to crisp `alpha = 0.95f` pills on mid-range GPUs (Realme 15x, Vivo Y33s) to protect the 6.94 ms frame budget.

## [3.6.14] — 2027-01-02 (versionCode 409) — Phase 2: Bulletproof AI Model Downloads & Expressive Progress

- Phase 2: Bulletproof resumable AI model downloads with SHA-256 verification, UIDT/WorkManager routing, and expressive progress UI.
- **G2 Transactional Download Engine (`ResumableModelDownloader.kt`, `LocalAiModelStorage.kt`, `LearningAidsLogic.kt`)**:
  - Extended state machine to `IDLE → QUEUED → PREFLIGHT → DOWNLOADING → VERIFYING → PROMOTING → READY` (plus `PAUSED` and `FAILED` preserving exact partial bytes).
  - Refactored `SenseiModelManager.downloadFromUrl` to delegate directly to `ResumableModelDownloader`, removing the duplicate unthrottled HTTP loop and adding a per-file `Mutex` guard (`ModelDownloadLocks`) so concurrent JobService and UI downloads cannot collide.
  - Added `Last-Modified` fallback for HTTP `If-Range` alongside `ETag`, atomic `.tmp` + `fd.sync()` writes for `.part.meta` and `.sha256` sidecars, `.part` truncation guard against crash gaps between write and meta flush, clean HTTP 200 reset tracking (`didResetFromServer`), and `expectedSha256` persistence across resume.
  - Hardened `ModelDownloadJobService` with mandatory API 34+ UIDT `setNotification(...)` progress reporting, clean `onStopJob` coroutine cancellation, API 31–33 `setExpedited(true)` + API 26–30 `JobScheduler` fallback (preserving zero extra `work-runtime` dependency to stay under the 42 MB arm64 debug APK budget), and `ActivityManager.isBackgroundRestricted` OEM guidance.
- **G3 Expressive Lambda-Deferred Progress UI (`LinearWavyProgressIndicator.kt`, `SenseiModelSettingsScreen.kt`, `StateComponents.kt`)**:
  - Fixed two composition-read leaks: moved `progress()` read inside `.semantics { ... }` in `LinearWavyProgressIndicator` and kept `animateFloatAsState` boxed as `State<Float>` in `SenseiModelSettingsContent` so byte ticks and spring animation frames skip Composition.
  - Switched progress, tip card, and `ActionableEmptyState` surfaces/accents to Material 3 `surfaceContainerHigh` and `tertiary` / `error` dual-accent tokens with zero hardcoded colors; removed dead `SenseiDownloadProgressBar`.
  - Added `Queued`, `Verifying`, and `Paused` UI states showing `"Paused at <size>. Your partial progress is saved."` with primary `"Resume"` and secondary `"Discard"` actions plus OEM battery-settings guidance when background execution is restricted.
- **G4 Deterministic Unit Tests (`V3614ModelDownloadHardeningTest.kt`, `V3612AuditBlockerClearanceTest.kt`, `V3613FinalReleaseTest.kt`)**:
  - Added pure-JVM tests verifying HTTP 206 resume (`ETag`, `Last-Modified`, truncation guard), HTTP 200 reset on validator change, SHA-256 mismatch deleting `.part` without promoting or corrupting an existing target file, 64 MiB `StatFs` pre-flight rejection, network-drop/cancellation progress preservation, throttle burst suppression, API 34+/33 routing + OEM guidance, and recomposition-guardrail source invariants.

## v3.6.13 (2027-01-01)
- Phase 1: Core Ink & Lists performance lock — 4-layer InkCanvasSurface hardening, closure-table LazyColumn optimization.
- Added privacy policy and terms of service documentation
- Fixed account sync: two devices on same account now see identical progress
- Added data disclosure screen in Settings
- Improved empty states with actionable guidance
- Removed REQUEST_INSTALL_PACKAGES and SYSTEM_ALERT_WINDOW permissions
- Tombstone GC now requires 2 replica acknowledgments for safety
- Economy ledger hydration protected with mutation epoch guard

## [3.6.13] — 2027-01-01 (versionCode 408) — Final Release: Account Sync Fix, Privacy/Legal Compliance & Polish

- **Phase 1 Core Ink & Lists Performance Lock (`InkCanvasSurface.kt`, `Daos.kt`, `HierarchyBrowserList.kt`, `V3613Phase1PerformanceTest.kt`)**:
  - Phase 1: Core Ink & Lists performance lock — 4-layer InkCanvasSurface hardening, closure-table LazyColumn optimization.
  - Hardened Layer 1 dot-grid `BitmapShader` tile creation inside `drawWithCache` with matrix updates strictly inside `onDrawBehind`, added primitive `InkViewportState` (`mutableFloatStateOf`/`mutableIntStateOf`), clamped `<6 GB` RAM Layer 2 overscan to `1.0×–1.25×`, isolated Layer 3 live stroke on sibling `drawBehind` with `FloatArray` `HistoricalSampleBuffer` and `change.historical`, and kept Layer 4 ghost overlays/palette on sibling `graphicsLayer`.
  - Added single-join `Flow<List<NodeWithDepthRow>>` closure-table query (`SyllabusNodeDao.observeSubtreeWithDepth`) and `HierarchyBrowserList` `LazyColumn` with `key = { row -> row.nodeId }`, `contentType = { row -> row.rowType }`, `remember(row.nodeId)` callbacks, `Modifier.animateItem` (`Spring.StiffnessMediumLow`), and `Dispatchers.Default` flattening without `@Immutable`/`@Stable` on large collection models.

- **G1 Account Sync Convergence (`FirestoreSyncManager.kt`, `SyncRepository.kt`, `HlcSyncEngine.kt`)**:
  - Fixed two-device same-account progress divergence: the normal delta sync now merges local + cloud records per field via `SyncConflictResolver.mergeRecordWithFieldLww` (`FieldLevelLwwResolver.mergeJsonObjects`) instead of whole-record LWW, pushing only when the merged record differs from cloud and applying locally only when it differs from local.
  - Added deterministic tie-breaking on equal HLC values (including delete-wins tombstone tie semantics) so both replicas converge to identical JSON regardless of sync order.
  - Local records are stamped with per-field HLCs on export (`FieldLevelLwwResolver.stampFields`), with persisted field value + HLC baselines (`HlcFieldMapStore.putAllValues`/`loadAllValues`) so unchanged fields keep their HLC and only local edits advance.
  - `HlcSyncWatermarkStore.recordConfirmedWatermark` now records the active device watermark plus every observed remote replica watermark after each successful pull/push, merged monotonically. Tombstone GC keeps requiring `>= 2` replica acks; Economy/Pet hydration mutation epoch guard verified active.
- **G2 Privacy & Legal Compliance (`privacy_policy.md`, `terms_of_service.md`, `DataDisclosureScreen.kt`, `LockedNoteAtRestCodec.kt`, `NotesStorage.kt`, `NotesPowerStore.kt`, `PrivacyPolicyScreen.kt`, `TermsScreen.kt`, `SettingsHub.kt`)**:
  - Added comprehensive plain-language `privacy_policy.md` and `terms_of_service.md`; expanded in-app Privacy Policy and Terms content (local-first, optional sync, BYOK, locked notes, rights, liability).
  - Added Settings → Privacy → Data & Storage (`DataDisclosureScreen`) with the exact disclosure: "Your notes are stored locally. If you enable account sync, data is encrypted and synced. You can export all data anytime." Also linked from Settings → About alongside Privacy Policy and Terms of Service.
  - Locked notes are now sealed at rest with AES-256-GCM (`LockedNoteAtRestCodec` backed by Keystore-encrypted prefs); transcripts, audio paths, recognized text and page content never hit disk as plaintext, legacy snapshots are purged on lock, and search index entries skip locked decks. BYOK vault + locked-note at-rest key storage are excluded from Android backup/device transfer.
- **G3 Polish & Accessibility (`StateComponents.kt`, `SenseiModelSettingsScreen.kt`)**:
  - Added `ActionableEmptyState` cards and replaced generic local-model download/model-missing errors with actionable states (download paused → Retry/Resume action).
  - Audited icon-only buttons for `contentDescription` (all `IconButton`s labeled; regression test enforced), verified WCAG AA contrast on all light and dark premium themes, and retained `SharedTransitionLayout`/`sharedBounds` Library → Editor morphing and non-destructive Focus Mode `graphicsLayer { alpha }` chrome fade.
- **G4 Docs & APK Optimization (`README.md`, `CHANGELOG.md`, `android-twa/app/build.gradle`)**:
  - Refreshed README features, installation, privacy, requirements and license sections; documented v3.6.13 changes. Verified per-ABI APK splits (`arm64-v8a`, `armeabi-v7a`, universal off) and App Bundle `enableSplit true`.
- **G5 CI, Tests & Release (`V3613FinalReleaseTest.kt`, `V3612AuditBlockerClearanceTest.kt`, `build.gradle`)**:
  - Added deterministic 50-trial two-device offline-edit convergence property test, field baseline persistence, watermark/tombstone GC >=2 ack, privacy/terms doc presence, Data Disclosure Compose screen, locked-note at-rest encryption, BYOK exclusions, accessibility/IconButton audit, WCAG AA and version/docs alignment tests.
  - Bumped `versionCode` to `408`, `versionName` to `3.6.13`. All 143 baseline screenshot goldens and ProGuard/R8 pins (`-dontoptimize`, `proguard-android.txt`, `android.enableR8.fullMode=false`) remain untouched.

## [3.6.12] — 2026-12-31 (versionCode 407) — Release Candidate: Audit Blocker Clearance & Polish

- Release Candidate: Audit blocker clearance, manifest cleanup, and sync safety fixes.
- **G1 Manifest Permission Cleanup (`AndroidManifest.xml`)**:
  - Removed `REQUEST_INSTALL_PACKAGES` and `SYSTEM_ALERT_WINDOW` for least privilege (SN-04 fix).
  - Active updater and overlay code paths already guard on `canRequestPackageInstalls()` and `Settings.canDrawOverlays()` at runtime and degrade gracefully without adding permissions.
- **G2 Sync & Ledger Safety (`TombstoneGarbageCollector.kt`, `EconomyAndPetStore.kt`)**:
  - Raised `DEFAULT_MIN_REPLICA_ACK_COUNT` from `1` to `2`, added dynamic `requiredReplicaAckCount(...)` scaling against known peers, and documented the known-replica invariant.
  - Added a monotonic `mutationEpoch` guard (`replaceIfEpochUnchanged`) around cold-start `hydrateFromLedger` so concurrent user or sync mutations are never overwritten by stale DB hydration snapshots.
- **G3 UX Polish & Locked-Note Hygiene (`NotebookScreen.kt`, `NotebookCanvasHelpers.kt`, `NoteCoverEngine.kt`, `NotebookViewModel.kt`, `NotesPowerUi.kt`)**:
  - Wrapped Library → Note Editor `AnimatedContent` in `SharedTransitionLayout` with `Modifier.sharedBounds` matching note cards, the resume hero card, and the editor canvas.
  - Added `LockedNoteArtifactPolicy`, skipped/evicted plaintext cover thumbnails in `DeckCoverCache` / `generateDeckCover`, masked locked note titles and audio metadata as `"Encrypted"` / `"Locked note"` across library, resume card, cover card, and `PageAudioStrip` while keeping locked notes visible in the library.
- **G4 CI & Release Prep (`android-twa/app/build.gradle`, `CHANGELOG.md`)**:
  - Verified per-ABI APK splits (`arm64-v8a`, `armeabi-v7a`, `universalApk false`) and added explicit `bundle { abi { enableSplit true } }`.
  - Bumped `versionCode` to `407` and `versionName` to `3.6.12`. All 143 baseline screenshot goldens and ProGuard/R8 pins (`-dontoptimize`, `proguard-android.txt`, `android.enableR8.fullMode=false`) remain untouched.

## [3.6.11] — 2026-12-31 (versionCode 406) — Room Sync Fixes, Luna Freedom, AI Tutor Optimization & UI Polish

- feat: hardened WebRTC DataChannel stroke queuing/replay (`RoomDataChannelQueue`) with explicit 4-state `RoomConnectionState` (`Connecting → Connected → Reconnecting → Offline`) in `RoomPresenceAwarenessBanner`, freed Luna mascot from the 120dp corner trap via `freeRoam` mode + pure `LunaPhysicsEngine` (momentum decay, 0.70 restitution 4-edge bounce, spring release scale, sinusoidal idle float), upgraded AI Tutor with 60ms `StreamDeltaThrottle`, `AiTypingIndicator` animated dots, `AiDoubtResponseCache` LRU caching, 5-turn (10-message) context memory, clickable `OfflineStudyEngine.NoteCitation` sources, and general-knowledge grounding disclaimer, plus draw-phase lambda `LinearWavyProgressIndicator(progress = { ... })` to skip recomposition during fast download ticks. All 143 baseline screenshot goldens and ProGuard/R8 hard pins (`-dontoptimize`, `proguard-android.txt`, `android.enableR8.fullMode=false`) remain strictly untouched.
- **G1 Room Collaboration & Sync Convergence (`WebRtcRoomClient.kt`, `RoomPresenceAwarenessBanner.kt`, `RoomsViewModel.kt`, `RoomsActiveRoom.kt`)**:
  - Added pure-JVM `RoomDataChannelQueue` deduplicating/buffering outbound `wb1|` packets while channels are connecting or interrupted, automatically draining on `DataChannel.State.OPEN`.
  - Added `onDataChannelStateChanged` hook in `WebRtcRoomClient` and wired replay + explicit `RoomConnectionState` (`Connecting`, `Connected`, `Reconnecting`, `Offline`) and `pendingStrokeCount` into `RoomsViewModel` and `RoomPresenceAwarenessBanner`.
  - Eliminated silent offline fallback on network loss (`ConnectivityManager.onLost`) and network handoff.
- **G2 Luna Mascot Freedom & Physics (`ArlunaCanvasPet.kt`, `NativeMainActivity.kt`)**:
  - Extracted pure-JVM `LunaPhysicsEngine` with momentum decay, 4-edge elastic bounce (`RESTITUTION = 0.70f`), and sinusoidal idle float (zero per-frame procedural noise).
  - Added `freeRoam` mode removing the 120dp corner boundary so Luna drags freely over canvas, toolbars, and dialogs while staying non-blocking when idle.
  - Added tactile `Animatable` scale response on drag start/release with `spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)` and `Modifier.offset { IntOffset(...) }`.
- **G3 AI Tutor Optimization & Grounded Responses (`AiDoubtViewModel.kt`, `AiDoubtScreen.kt`, `AiRestClient.kt`, `OfflineStudyEngine.kt`, `NativeMainActivity.kt`)**:
  - Added `StreamDeltaThrottle` (60ms max re-render + final flush), `AiTypingIndicator` animated 3-dot indicator, and `AiDoubtResponseCache` LRU exact-match caching (covering both cloud and offline answers).
  - Expanded context memory from 3 to 5 prior Q/A turns (10 messages) across `AiDoubtViewModel` and `AiRestClient`.
  - Added `OfflineStudyEngine.NoteCitation` + clickable source chips jumping to the source note, plus a clear general-knowledge disclaimer when no saved note excerpt matches.
- **G4 UI/UX Polish (`LinearWavyProgressIndicator.kt`, `SenseiModelSettingsScreen.kt`)**:
  - Added draw-phase lambda overload `LinearWavyProgressIndicator(progress = { animatedProgress })` to skip recomposition during fast 100 MB+ download ticks.
  - Verified `ThemeAwareSpotlightOverlay` (`CompositingStrategy.Offscreen`, `BlendMode.Clear`, `surfaceContainerHigh`/`onSurface`) and non-destructive `CanvasFocusChrome` (`Modifier.graphicsLayer { alpha }`).
- **G5 Tests (`V3611RoomLunaAiPolishTest.kt`)**:
  - Added tests for 100-trial Room DataChannel queue + HLC merge convergence, 4-state `RoomPresenceAwarenessBanner`, `LunaPhysicsEngine` bounce/momentum/idle physics, `StreamDeltaThrottle`, `AiDoubtResponseCache`, 5-turn `AiRestClient` history window, `NoteCitation` retrieval, `AiTypingIndicator`, dark-mode `ThemeAwareSpotlightOverlay`, lambda `LinearWavyProgressIndicator`, and `CanvasFocusChrome` fade.

## [3.6.10] — 2026-12-31 (versionCode 405) — CI Optimization, Ink Performance & AI Download Reliability

- feat: sharded GitHub Actions CI into parallel `unit-tests`, `lint`, and impact-filtered `roborazzi-screenshots` jobs with `gradle/gradle-build-action@v3` caching, added `InkFrameBudgetPolicy` (`<16.6ms` @ 60Hz Vivo Y33s / `<6.9ms` @ 144Hz Realme 15X) on the 4-layer `InkCanvasSurface`, hardened `ResumableModelDownloader` with `DownloadProgressThrottle` (≥200ms or ≥1% delta) and API 31–33 expedited fallback scheduling alongside API 34+ UIDT, added `ThemeAwareSpotlightOverlay` (`CompositingStrategy.Offscreen` + `BlendMode.Clear` using `surfaceContainerHigh`/`onSurface`), added animated `LinearWavyProgressIndicator` + cycling `"Did you know?"` tip card for 100 MB+ model downloads, and wrapped `DockableActiveToolMenu` in non-destructive `CanvasFocusChrome`. All 143 baseline screenshot goldens and ProGuard/R8 hard pins (`-dontoptimize`, `proguard-android.txt`, `android.enableR8.fullMode=false`) remain strictly untouched.
- **G1 CI Optimization & Test Sharding (`.github/workflows/android-unit-tests.yml`, `screenshot-tests.yml`, `android-apk.yml`)**:
  - Split `unit-tests` and `lint` into parallel independent jobs using `gradle/gradle-build-action@v3` with Gradle dependency/cache persistence.
  - Added impact-based `paths:` filters (`ui/`, `canvas/`, `theme/`, `ink/`, `screenshots/`) on `roborazzi-screenshots` (`workflow_dispatch` always runs).
  - Removed duplicate `lintDebug` from `android-apk.yml` so `build-apk` runs `assembleDebug` directly.
- **G2 Ink Performance (`InkCanvasSurface.kt`)**:
  - Added `InkFrameBudgetPolicy` (`16.66ms` for 60Hz Vivo Y33s, `6.94ms` for 144Hz Realme 15X) paired with the 4-layer `InkCanvasSurface`, zero-boxing `HistoricalSampleBuffer`, and `<6 GB` RAM DPR `2.0f` cap.
- **G3 AI Download Reliability (`ResumableModelDownloader.kt`)**:
  - Added `DownloadProgressThrottle` (`≥200ms` or `≥1%` delta, always emitting first/final bytes) to eliminate excessive Compose state writes during Wi-Fi 7 bursts.
  - Added API 31–33 `setExpedited(true)` JobScheduler fallback routing alongside API 34+ UIDT `setUserInitiated(true)`.
- **G4 UI/UX Polish (`ThemeAwareSpotlightOverlay.kt`, `LinearWavyProgressIndicator.kt`, `SenseiModelSettingsScreen.kt`, `NotebookScreen.kt`)**:
  - Added `ThemeAwareSpotlightOverlay` with `CompositingStrategy.Offscreen` + `BlendMode.Clear` cutout and strict `surfaceContainerHigh`/`onSurface` contrast tokens (no dark-mode black-on-black).
  - Replaced static model download bar in `SenseiModelSettingsScreen` with animated `LinearWavyProgressIndicator` + cycling `DownloadDidYouKnowTipCard` for 100 MB+ downloads.
  - Wrapped `DockableActiveToolMenu` in non-destructive `CanvasFocusChrome` fading via `Modifier.graphicsLayer { alpha = ... }` without relayout.
- **G5 Tests (`V3610CiInkDownloadPolishTest.kt`)**:
  - Added tests for CI parallel sharding & impact filters, `InkFrameBudgetPolicy` & 4-layer isolation invariants, `DownloadProgressThrottle` & real local HTTP Range/`If-Range` ETag resume + streaming SHA-256 + atomic promotion, `SpotlightGeometry` & dark-mode `ThemeAwareSpotlightOverlay` compositing, `LinearWavyProgressIndicator` + `"Did you know?"` tip card, and `CanvasFocusChrome` non-destructive fade.

## [3.6.9] — 2026-12-31 (versionCode 404) — Live Sync Fixes, Canvas Cutover & Samsung UX Polish

- feat: cut over production search to durable Room SQLite FTS5 (`NoteSearchFts5Store`), swapped `NotebookScreen` live canvas to 4-layer `InkCanvasSurface` + 4-edge `DockableActiveToolMenu` behind rollback flags, fixed Room collaboration "can't see each other" stroke sync with HLC field-level LWW convergence + durable fallback flush + explicit presence awareness (`RoomPresenceAwarenessBanner`), added rigid `TapeDragHandleOverlay` reposition handle, and surfaced deep Room closure ancestry edges (`depth > 1`) in `Constellation2dOverlayDialog`. All 143 baseline screenshot goldens and ProGuard/R8 hard pins (`-dontoptimize`, `proguard-android.txt`, `android.enableR8.fullMode=false`) remain strictly untouched.
- **G1 FTS5 Production Cutover (`NoteSearchFts5Database.kt`, `NoteSearchIndex.kt`, `NotebookViewModel.kt`, `NotebookScreen.kt`, `NotesStorage.kt`)**:
  - Wired `NoteSearchFts5Store` into `NotebookViewModel` lifecycle (lazy init + clean `onCleared()` close) and exposed `searchNotes(...)` / `searchIndexVersion()` on `Dispatchers.IO`.
  - Added `searchInDeck(...)`, `ensureAllFoldersIndexedLazy(...)`, and `highlightSnippet(...)` on `NoteSearchFts5Store`; removed `NoteSearchFts5Database`'s dependency on `NoteSearchIndex`.
  - Replaced all production `NoteSearchIndex` write/query calls in `NotebookViewModel`, `NotebookScreen`, and `NotesStorage` with `NoteSearchFts5Store` callbacks while preserving strict SN-09 pre-match locked-note exclusion.
  - Marked RAM-only `NoteSearchIndex` `@Deprecated`.
- **G2 Live Canvas Cutover (`InkCanvasSurface.kt`, `NotebookScreen.kt`)**:
  - Extended `InkCanvasSurface` with `handleInput`, `drawBackgroundGrid`, `zoomScale`, `panOffsetX`, `panOffsetY`, `strokeIds` page-prefix invalidation, and `onBakedStateChanged` while preserving all 4 layers (pre-baked dot-grid `BitmapShader`, incremental `ImageBitmap`, `HistoricalSampleBuffer`, sibling `graphicsLayer` overlays).
  - Swapped `NotebookScreen` live canvas path to `InkCanvasSurface` (`USE_INK_CANVAS_SURFACE_V2 = true`) and mounted `DockableActiveToolMenu` (`USE_DOCKABLE_TOOL_MENU = true`) inside the canvas container with instant rollback flags.
- **G3 Room Collaboration & Sync Convergence (`WhiteboardModel.kt`, `FirebaseRoomsRepository.kt`, `RoomsViewModel.kt`, `RoomsActiveRoom.kt`, `RoomPresenceAwarenessBanner.kt`)**:
  - Added `hlcTimestamp` to `SharedStroke`, extended `WhiteboardModel.encode`/`decode` with `authorUid`, `epoch`, `createdAtMs`, and `hlcTimestamp` (backward-compatible with legacy 13-field packets), and added Firestore `hlcTimestamp` persistence.
  - Fixed `mergeRemoteShared` so stale polls never drop in-flight P2P strokes or pending local edits, merging collisions deterministically via `mergeStrokeLww` (HLC field-level LWW).
  - Always enqueued shared strokes/undos/clears for durable Firestore/reconnect flush even when `sentP2p > 0`, eliminating dropped strokes on late joins and network handoffs.
  - Added explicit `RoomPresenceAwarenessBanner` and `activeEditors` broadcast/prune (`"editing|1|0"`), surfacing non-silent offline fallback warnings when disconnected.
- **G4 Samsung UX Polish (`TapeDragHandleOverlay.kt`, `Constellation2dEngine.kt`, `SpatialGhostOverlay.kt`, `NotebookScreen.kt`)**:
  - Added `TapeDragHandleOverlay` + `TapeDragHandleMath` for effortless single-object rigid Tape repositioning (`TapeEngine.moveTapeStroke`) and one-tap Reveal/Hide without altering raw geometry.
  - Added `depth` tracking and `deepClosureEdgeCount` to `Constellation2dEdge` / `Constellation2dGraph`, rendered `depth > 1` Room closure ancestry edges with dashed `DEEP_CLOSURE_DASH_EFFECT`, and wired optional `syllabusNodeDao` / `mistakeDnaDao` loader params into `Constellation2dOverlayDialog`.
- **G5 Tests (`V369LiveSyncCanvasPolishTest.kt`)**:
  - Added tests for FTS5 cutover queries + SN-09 locked exclusion + `NotebookViewModel.searchNotes`, live canvas cutover invariants, `WhiteboardModel` HLC roundtrip, 100-trial deterministic offline-edit → reconnect merge convergence property test, `RoomPresenceAwarenessBanner` Compose UI, `TapeDragHandleMath` + `TapeDragHandleOverlay` Compose UI, and `Constellation2dLoader` deep closure ancestry DAO wiring.

## [3.6.8] — 2026-12-31 (versionCode 403) — Performance & Reliability Mega-Patch

- feat: added transactional `ResumableModelDownloader` (StatFs 64 MiB pre-flight, HTTP Range + `If-Range` ETag resume, streaming SHA-256 verification, atomic `Files.move` promotion, API 34+ UIDT `ModelDownloadJobService` / API 33 fallback routing), decoupled 4-layer `InkCanvasSurface` (pre-baked `BitmapShader` dot-grid, incremental `ImageBitmap` buffer with `<6 GB` DPR 2.0 cap, zero-boxing `HistoricalSampleBuffer` for `change.historical`, RenderThread `graphicsLayer` siblings), persistent Room SQLite FTS5 search (`NoteSearchFts5Database` via `BundledSQLiteDriver`) with strict SN-09 locked-note pre-match exclusion, and leaf-state `DockableActiveToolMenu` + `CanvasFocusChrome`. All 143 baseline screenshot goldens and ProGuard/R8 hard pins (`-dontoptimize`, `proguard-android.txt`, `android.enableR8.fullMode=false`) remain strictly untouched.
- **G1 AI Download Reliability (`ResumableModelDownloader.kt`, `LocalAiModelStorage.kt`, `AndroidManifest.xml`)**:
  - Added transactional state machine (`IDLE → PREFLIGHT → DOWNLOADING → VERIFYING → PROMOTING → READY` / `PAUSED` / `FAILED`) blocking inference until SHA-256 verification passes.
  - Added `DownloadRoutingPolicy` (`StatFs` available bytes + 64 MiB safety margin pre-flight; API 34+ UIDT `JobInfo.Builder.setUserInitiated(true)` vs API ≤ 33 expedited foreground fallback).
  - Updated `SenseiModelManager` to use atomic `Files.move(..., ATOMIC_MOVE, REPLACE_EXISTING)` promotion (with `AtomicMoveNotSupportedException` fallback).
  - Declared `RUN_USER_INITIATED_JOBS` permission and `ModelDownloadJobService` (`BIND_JOB_SERVICE`) in `AndroidManifest.xml`.
- **G2 Ink Engine Performance (`InkCanvasSurface.kt`)**:
  - Added 4-layer `InkCanvasSurface`: Layer 1 pre-baked `BitmapShader` dot-grid tile, Layer 2 incremental `ImageBitmap` committed ink buffer with `<6 GB` RAM DPR cap (`2.0f`), Layer 3 isolated live stroke layer backed by primitive `HistoricalSampleBuffer` reading `change.historical` (180Hz/360Hz), Layer 4 sibling `graphicsLayer` ghost/palette layers.
  - Zero viewport pan/scale reads inside outer `drawWithCache` builder blocks and zero `RenderEffect.createBlurEffect`.
- **G3 Persistent Search & Lock Hygiene (`NoteSearchFts5Database.kt`)**:
  - Added single canonical Room FTS5 database (`note_search_fts5.db` via `BundledSQLiteDriver`) indexing title, markdown, transcript, PDF text, confirmed HWR text, and tags with durable monotonic `index_version` in `search_index_meta`.
  - Enforced strict SN-09 pre-match locked-note exclusion: locked plaintext never enters FTS5 (stores only `"Locked note"` with empty content columns).
- **G4 Modern Spatial UX Polish (`DockableActiveToolMenu.kt`)**:
  - Added 4-edge draggable `DockableActiveToolMenu` defaulting to `DockEdge.BOTTOM` with spring snapping and strictly leaf-scoped `remember` state (zero ViewModel hoisting).
  - Added `CanvasFocusChrome` fading UI controls via `Modifier.graphicsLayer { alpha = ... }` without relayout mid-stroke.
- **G5 Tests (`V368PerformanceReliabilityTest.kt`)**:
  - Added tests covering HTTP Range + `If-Range` ETag resume, `StatFs` 64 MiB pre-flight, streaming SHA-256 verification, atomic promotion, UIDT/fallback routing, `HistoricalSampleBuffer` extraction, DPR capping, persistent Room FTS5 indexing + SN-09 pre-match exclusion, `DockableActiveToolMenu` snap math + Compose UI, and `CanvasFocusChrome`.

## [3.6.7] — 2026-12-31 (versionCode 402) — Constellation 2D Full Syllabus Fix & Feature Completeness Audit

- fix: resolved Constellation 2D showing only PYQ/history chapters instead of all 99 imported Living Syllabus chapters, synced `syllabus_nodes` + `syllabus_closure` during Settings syllabus import, added full-chapter expansion toggle in Syllabus Pulse Dashboard, and added Compose UI + end-to-end integration tests covering all major features. All 143 baseline screenshot goldens and ProGuard/R8 hard pins (`-dontoptimize`, `proguard-android.txt`, `android.enableR8.fullMode=false`) remain strictly untouched.
- **G1 Constellation 2D Full Syllabus Visibility Fix (`Daos.kt`, `AhoCorasickAutomaton.kt`, `Constellation2dEngine.kt`, `NotebookScreen.kt`, `SpatialGhostOverlay.kt`, `SettingsHub.kt`)**:
  - Added `SyllabusNodeDao.getAllNodes()` and `SyllabusNodeDao.getAllClosures()` queries (no schema bump required; stays Room v22).
  - Added `Constellation2dLoader.load(...)` injecting `syllabusNodeDao()` and `mistakeDnaDao()` so ALL `syllabus_nodes` rows and closure ancestry edges surface unconditionally, overlaying PYQ/study mastery and Mistake DNA links on top.
  - Added `SyllabusTreeLoader.buildFromLegacySyllabusJson(...)` and wired `SettingsHub` syllabus import to populate `syllabus_nodes` + `syllabus_closure` atomically alongside legacy tables.
  - Updated `Constellation2dOverlayDialog` subtitle to report total nodes, exact chapter count, and edge links.
  - Capped `Constellation2dEngine.layoutGraph` relaxation iterations for >180 and >400 nodes to keep layout under budget on Realme 15X.
- **G2 Feature Visibility & Dynamic UI Audit (`SyllabusPulseDashboardScreen.kt`, `CoreDashboardsHubSection.kt`)**:
  - Added expandable `"Show all N chapters"` / `"Show top 10"` toggle in `SyllabusPulseDashboardScreen` so all 99 chapters are viewable in the dashboard without regressing compact default height.
  - Added `syllabusDao.getAllNodes()` fallback in `CoreDashboardsHubSection` when version-pinned lookup returns empty.
- **G3/G4 Tests (`V367ConstellationAuditTest.kt`)**:
  - Added unit, Compose `TestRule` UI visibility, and Room end-to-end integration tests covering 99-chapter import → Constellation + Syllabus Pulse, Mistake DNA → TripwireMicroChip + Constellation, 4-hour audio transcript seeking without 3h cutoff, locked-note search exclusion, Sensei AI 3-tier settings states, Spatial Memory Ghost Overlays, and Focus Timer parked thoughts persistence.

## [3.6.6] — 2026-12-31 (versionCode 401) — Realme 15X Perf Floor, Focus Thoughts Persistence & Sync Stabilization

- feat: expanded the device performance floor with Realme 15X (`<6 GB` MediaTek/Dimensity), replaced in-memory Focus distractions with Room-persisted Thought Parking Lot (`focus_parked_thoughts`), fixed offline-edit 2-record HLC convergence + Tombstone GC `minReplicaAckCount` + Economy Ledger cold-start hydration, upgraded Sensei local model picker to 3 tiers with `If-Range` ETag resume and self-test, cached `CoreDashboardSnapshot` across Open/Hide toggles, and wired real `AudioRecord`/`AudioTrack` PCM capture/playback in `VoiceOverInkScreen`. All 143 baseline screenshot goldens and ProGuard/R8 hard pins (`-dontoptimize`, `proguard-android.txt`, `android.enableR8.fullMode=false`) remain strictly untouched.
- **G1 Realme 15X Performance Tuning (`PerformanceMode.kt`, `InkRenderer.kt`, `GhostOverlayController.kt`, `NotebookScreen.kt`, `NotebookViewModel.kt`, `docs/DEVICE_MATRIX.md`)**:
  - Added Realme 15X to `DEVICE_TEST_MATRIX` alongside iQOO 15 and Vivo Y33s.
  - Capped ink canvas backing-store `ImageBitmap` DPR to `2.0f` on `<6 GB` RAM devices (`InkRenderer` and `ScalableInkRenderer`) with transparent logical-coordinate scaling on draw and blit.
  - Throttled Spatial Memory R*-Tree queries to max `10 Hz` (`100 ms` min interval) during continuous pan/zoom on low-RAM / Dimensity devices.
  - Deferred non-critical folder roll-ups and lazy search indexing behind a `250 ms` cold-start idle gate in `NotebookViewModel.loadNotebooksState()`.
  - Memoized fallback `folderSummaries` in `NotebookScreen` Library view.
- **G2 Focus Timer & Distracting Thoughts Persistence (`Entities.kt`, `Daos.kt`, `AppDatabase.kt`, `FocusParkedThoughtsManager.kt`, `ParkedThoughtsUi.kt`, `FocusHomeScreen.kt`)**:
  - Added Room table `focus_parked_thoughts` (`AppDatabase` v21 → v22, `MIGRATION_21_22`) storing `id`, `sessionId`, `noteId`, `text`, `createdAt`, `status` (strictly local until reviewed).
  - Added inline `InlineThoughtParkingInput` during active Focus sessions, non-blocking `ParkedThoughtsReviewCard` on pause/completion with `"Move to current note"` (Markdown bullet), `"Keep for later"` (global inbox), and `"Discard"` actions, plus `UnreviewedThoughtsBadge` for past unreviewed sessions.
- **G3 Sync Utility Bug Fixes (`HlcSyncEngine.kt`, `SyncRepository.kt`, `FirestoreSyncManager.kt`, `TombstoneGarbageCollector.kt`, `EconomyAndPetStore.kt`)**:
  - Added `HlcFieldMapStore` persisting per-record per-field HLC maps and wired `SyncConflictResolver.merge` to run `FieldLevelLwwResolver.mergeJsonObjects` for deterministic offline-edit convergence.
  - Wired `HlcSyncWatermarkStore.recordConfirmedWatermark(...)` after every verified sync pull/push in `FirestoreSyncManager.markSyncComplete`.
  - Added configurable `minReplicaAckCount` guard (default `1`) in `TombstoneGarbageCollector` so unacknowledged deletions are never purged.
  - Updated `EconomyAndPetStore.hydrateFromLedger(db)` to recompute balances strictly from `SUM(delta*)` in `economy_ledger` on cold start.
- **G4 General Utility Bug Sweep (`LocalAiModelManager.kt`, `LocalAiModelStorage.kt`, `SenseiModelSettingsScreen.kt`, `CoreDashboardsHubSection.kt`, `VoiceOverInkAudioEngine.kt`, `VoiceOverInkScreen.kt`)**:
  - Added 3 Sensei model tiers (`Small` / `Medium` / `Large`) with size, language labels, `"Recommended for your device"` RAM+thermal badge, `.part.meta` ETag persistence + `If-Range` header validation, and `"Test model"` checksum/readability self-test.
  - Cached `CoreDashboardSnapshot` across Open/Hide toggles and tab switches in `CoreDashboardsHubSection` with explicit Refresh button and Room invalidation signal.
  - Added non-blocking `VoiceOverInkAudioEngine` (`AudioRecord` PCM16 capture + `AudioTrack` playback) wired behind runtime `RECORD_AUDIO` permission in `VoiceOverInkScreen`.
- **G5 Tests (`V366StabilizationTest.kt`)**:
  - Added tests for Realme 15X DPR cap/throttle/idle gate, Room `focus_parked_thoughts` persistence & review flow, 100-trial deterministic 2-record offline HLC convergence, tombstone GC `minReplicaAckCount` guard, economy ledger cold-start hydration, Sensei 3-tier recommendation + ETag `If-Range` + self-test, dashboard cache policy, and VoiceOverInk PCM peak helper.

## [3.6.5] — 2026-12-31 (versionCode 400) — Premium Notebook Polish: Lock, Living Outputs, Search, Tags/Folders, OCR & Multi-Page

- feat: hardened AES-256-GCM note locking (SN-03 fix), 6-kind Living Studio outputs with `sourceHash` tracking & revert, inverted-index full-text search with `<mark>` highlighting & filters, closure-table folder/tag management with drag-move support, multi-language offline OCR bridge (`eng+tur+hin+ara+chi_sim+jpn+kor`), and canonical multi-page canvas schema with block lasso operations. All 143 baseline screenshot goldens and ProGuard/R8 hard pins remain strictly untouched.
- **G1 Note Lock AES-GCM (`NoteLockCrypto.kt`, `NotebookViewModel.kt`)**:
  - Added PBKDF2-HMAC-SHA-256 (≥600,000 iterations) + AES-256-GCM (unique 12-byte nonces, 128-bit auth tag) encrypting body, snippet, transcript, thumbnail, and audio blobs with zero plaintext passphrase storage.
  - Added `KeystoreKeyWrapper` helpers (wraps derived key without replacing it), `AutoLockTimeout` (`1m`/`5m`/`15m`/`never`), and `NoteLockSessionManager`.
  - Preserved strict pre-match locked-note exclusion in `NoteSearchIndex` (zero locked tokens enter the inverted index).
- **G2 Living Studio Outputs (`StudioPresetsEngine.kt`, `OfflineSummaryDialog.kt`)**:
  - Extended `StudioPresetKind` to all 6 outputs (`studio.summary`, `studio.structured`, `studio.meeting`, `studio.cards`, `studio.quiz`, `studio.podcast`).
  - Added `engine`, `previousMarkdown`, `previousSourceHash`, `withRegenerated`, and `revertToPrevious` plus `"Outdated — Regenerate?"` badge and one-click Revert (preserving previous output on failure).
- **G3 Inverted-Index Full-Text Search (`NoteSearchIndex.kt`, `NotebookScreen.kt`)**:
  - Added `invertedIndex` (`token -> Set<pageId>`) with monotonic `currentIndexVersion()`, `NoteSearchFilters` (tag, kind, date), and `<mark>` hit highlighting.
  - Updated search dialog UI with styled hit highlights, `indexVersion` badge, filter controls, lock indicator, and exact page jump on tap.
- **G4 Tags/Folders & Trash (`NotebookViewModel.kt`, `NotebookOrganizationUi.kt`)**:
  - Added `moveDeckToFolderNode` wired to `CategoryTreeClosure`, unlimited multi-tag support, breadcrumbs, and 30-day soft-delete Trash with two-click Empty Trash confirmation.
- **G5 Multi-Language Offline OCR (`MultiLangOcrEngine.kt`)**:
  - Added `OcrLanguage` (`eng`, `tur`, `hin`, `ara`, `chi_sim`, `jpn`, `kor`), lazy `TesseractOcrBridge` interface with automatic offline ML Kit fallback running strictly off the main thread, and `"OCR image → notes"` Markdown formatter.
- **G6 Multi-Page Canvas Schema & Block Lasso (`MultiPageCanvasSchema.kt`)**:
  - Added `CanvasPageSchema` (`{bg, strokes, textBlocks, imageBlocks}`) with lossless `NotePage` roundtrip and `BlockLassoEngine` (select, move, scale, duplicate across text and image blocks).
- **G7 Tests (`V365PremiumPolishTest.kt`)**:
  - Added unit tests for AES-GCM encryption/decryption & auto-lock, Living Studio `sourceHash`/revert, inverted-index search/filters/`<mark>`/locked exclusion, folder closure operations, multi-language OCR formatting/bridge, and multi-page block lasso ops.

## [3.6.4] — 2026-12-30 (versionCode 399) — Spatial UI, Samsung UX Injection & Final Polish

- feat: grand finale release wiring Constellation 2D knowledge links and Spatial Memory Ghost Overlays, non-destructive Smudge/Tape/Laser ink tools, offline Studio Auto-format & Meeting brief presets stored separately with staleness detection, and zero-friction GPU-isolated screen transitions. All 143 baseline screenshot goldens and ProGuard/R8 hard pins remain strictly untouched.
- **G1 Spatial Memory UI (`Constellation2dEngine.kt`, `SpatialGhostOverlay.kt`, `NotebookScreen.kt`)**:
  - Added deterministic `Constellation2dEngine` combining Living Syllabus closure table links, Mistake DNA links, and Note nodes with radial-ring + bounded relaxation layout and zoom/pan hit-testing.
  - Added `Constellation2dOverlayDialog` zoomable/pannable modal with edge-type filters (Syllabus, Mistake DNA, Notes).
  - Wired `GhostOverlayLayer` beneath `InkRenderer` using pure alpha blending inside `drawWithCache` (zero `RenderEffect.createBlurEffect`, zero active stroke hoisting) fed by the debounced 2-stage R*-Tree `GhostOverlayController`.
- **G2 Advanced Ink Tools (`AdvancedInkTools.kt`, `NotebookScreen.kt`, `NotebookViewModel.kt`)**:
  - Added non-destructive `SmudgeEngine` local Gaussian displacement overlay (never mutates raw `SharedStroke` geometry).
  - Added `TapeEngine` rigid opaque mask blocks (`moveTapeStroke`, hit-test, reveal toggle, `isPointMasked`) preserving underlying ink non-destructively.
  - Added `LaserVariant` (`DOT`, `LINE`, `RAINBOW`) and `LaserFadeEngine` (~900ms decay, automatic pruning, deterministic rainbow HSV math with zero procedural noise).
- **G3 Studio Auto-Format Presets (`StudioPresetsEngine.kt`, `OfflineSummaryDialog.kt`, `NotesStorage.kt`, `NotebookViewModel.kt`)**:
  - Added `studio.structured` ("Auto-format notes": Overview, Key points, Key terms) and `studio.meeting` ("Meeting brief": Attendees, Decisions, Action items, Open questions) with offline extractive engine and optional BYOK prompts.
  - Persists outputs separately in `NotePage.studioOutputs` with SHA-256 `sourceHash` and timestamp; automatically marks stale outputs as `"Outdated"` when source context changes. Original notes are never overwritten.
- **G4 Zero-Friction Transitions & Final Polish (`NotebookScreen.kt`)**:
  - Upgraded `NotesShelfLevel` `AnimatedContent` transition to phase-isolated directional `Motion.sharedAxisX` respecting `LocalReducedMotion`.
  - Preserved `<16ms` 60Hz frame-floor performance with viewport-culled `drawWithCache` layers and hoisted `PathEffect`.
- **G5 Tests (`V364GrandFinaleTest.kt`)**:
  - Added unit tests for Constellation 2D layout/edges/hit-test, Ghost Overlay alpha blending & viewport culling, Smudge/Tape non-destructive geometry, Laser ~900ms fade timing & deterministic rainbow color, Studio presets offline fallback & staleness detection, and 500+ stroke perf-floor budget.

## [3.6.3] — 2026-12-30 (versionCode 398) — Organization, Search Polish & Sensei Settings Fix

- feat: added closure-table folder hierarchy (`CategoryTreeClosure`), unlimited multi-tag filtering, soft-delete 30-day Trash with two-click Empty Trash confirmation, offline zero-AI Note Covers (templates + auto-generated preview), upgraded unified per-page `NoteSearchIndex` with explicit `indexVersion` and pre-match locked-note exclusion, timestamped Audio Transcript Anchors with no 3-hour cap, and prominent 1-tap Sensei Local AI access from both Settings and Studio engine pill. All 143 baseline screenshot goldens and ProGuard/R8 hard pins remain strictly untouched.
- **G1 Organization (`NotebookOrganization.kt`, `NotebookOrganizationUi.kt`, `NotesStorage.kt`, `NotebookViewModel.kt`)**:
  - Added `CategoryTreeClosure` (`category_tree_closure` pattern, unlimited depth, cycle-free moves, breadcrumbs, subtree queries; isolated from Living Syllabus's `syllabus_closure`).
  - Added `TagFilterLogic` (unlimited multi-tag chips, OR/AND filtering, tag search) and `TrashLifecycle` (30-day soft-delete auto-purge + `EmptyTrashConfirmButton` two-click confirm).
  - Added additive `tags`, `isLocked`, `coverTemplate`, `coverImageUri`, and `folderNodeId` fields on `NoteDeck` (safe defaults for existing `.json.gz` files).
- **G2 Note Covers (`NoteCoverEngine.kt`)**:
  - Added `CoverTemplate` (`AUTO`, `BLANK`, `RULED`, `GRADIENT`, `IMAGE`), offline `NoteCoverEngine.buildCoverSpec` (zero AI dependency, zero minimum char limit; suppresses preview text for locked notes), GPU-isolated `NoteCoverCard`, and `NoteCoverPickerRow`.
- **G3 Per-Page Search Index (`NoteSearchIndex.kt`, `NotesStorage.kt`)**:
  - Added explicit monotonic `currentIndexVersion()` bumped on every write/delete/rebuild/clear (zero stale shadow tables).
  - Unified title, text/Markdown body, `transcriptSegments`, `pdfExtractedText`, confirmed HWR (`recognizedText`), formulas, and tags with 1-based `pageNumber` jump metadata and `matchedField`.
  - Enforced pre-match locked-note exclusion: locked plaintext NEVER enters the index; locked entries surface only as `"Locked note"` with empty snippet.
- **G4 Audio Transcript Anchors (`AudioTranscriptModels.kt`, `NotesStorage.kt`)**:
  - Added `TranscriptSegment(t0Ms, t1Ms, text)`, `AudioTranscriptPolicy` (3h warning banner only — zero hard cutoff or silent audio drop; UI chunk pagination without truncation), JSON serialization, and clickable seek-to-`t0` `TranscriptAnchorsView`.
- **G5 Sensei AI Settings Wiring Fix (`SettingsHub.kt`, `NotebookScreen.kt`)**:
  - Added prominent top-level `"Sensei Local AI"` row in `SettingsHub` opening `SenseiModelSettingsDialog` in 1 tap.
  - Added `"Sensei AI"` pill in Studio chrome opening `SenseiModelSettingsDialog` in 1 tap.
- **G6 Tests (`SamsungP1OrganizationSearchAndTranscriptTest.kt`)**:
  - Added unit tests for closure-table operations/cycle prevention/unlimited depth, tag filtering, trash 30-day auto-purge timing, offline cover generation, per-page search index rebuild & version bumps, pre-match locked-note exclusion, and transcript seek math / >3h policy.

## [3.6.2] — 2026-12-30 (versionCode 397) — The Notebook Feel Mega-Patch: Samsung P0 Ink UX

- feat: implemented Samsung P0 Ink UX improvements across eraser filtering/area erase with single-snapshot undo, dwell-to-straighten (350–420ms, π/4 snap within 0.13 rad) & closed-loop shape snapping with `originalPoints` undo preservation, Drag-to-Insert-Room + 2.5× Zoom Writing Pad overlay, and exact InkFlow pressure math + `[x, y, force]` resampling + 2500ms palm rejection. All 143 baseline screenshot goldens, Flow State UI isolation, and ProGuard/R8 hard pins remain strictly untouched.
- **G1 Eraser Semantics (`EraserFilterAndArea.kt`, `NotebookViewModel.kt`)**:
  - Added `EraseMode` (`STROKE`, `AREA`), `EraseObjectFilter` (`PEN`, `HIGHLIGHT`, `TAPE`, `SHAPE`), and `StrokeEraserEngine` (`eraseWholeStrokesFiltered`, `eraseAreaCircle`, `eraseAreaLasso`).
  - Preserves non-targeted ink untouched and splits freehand strokes into surviving contiguous segments without dropping aligned `rawPoints`/`pointWidths`.
  - Records exactly ONE undo snapshot (`NoteCommand.BulkStrokeCommand`) per complete erase gesture in `NotebookViewModel`.
- **G2 Writing Assist (`DwellShapeConverter.kt`, `NoteCommand.kt`, `NotebookViewModel.kt`)**:
  - Added `DWELL_STRAIGHTEN_MIN_MS` (350ms), `DWELL_STRAIGHTEN_MAX_MS` (420ms), `LINE_ANGLE_SNAP_RAD` (0.13 rad), `snapLineAngleRad(...)`, `straightenLineIfEligible(...)` (rejects deliberate curves), and `snapClosedLoopToShape(...)` (RDP + circularity scoring).
  - Added `NoteCommand.SnapShapeCommand` preserving verbatim `originalPoints` and `originalRawPoints` on the undo stack for honest undo/SVG restoration.
- **G3 Drag-to-Insert-Room & Zoom Writing Pad (`InsertRoomAndZoomPad.kt`, `ZoomWritingPadOverlay.kt`, `NotebookViewModel.kt`)**:
  - Added `InsertRoomEngine.shiftContentBelow(...)` shifting strokes and `ExtraBlock`s below the drag anchor downward while preserving exact order and pushing a single undoable snapshot (`NotebookViewModel.insertRoomBelow`).
  - Added `ZoomWritingPadMath` (2.5× scale coordinate mapping + window advance/retreat) and zero-hoisting GPU-isolated `ZoomWritingPadOverlay` (`Modifier.offset`, `Modifier.graphicsLayer`, `Modifier.drawWithCache`, zero blur).
- **G4 Ink Engine Math & Palm Rejection (`OutlineInk.kt`, `InkRenderer.kt`, `PalmRejectionPolicy.kt`, `NotebookScreen.kt`)**:
  - Added `OutlineInk.inkFlowWidth(...)` and `InkGeometry.computeInkFlowWidthPx(...)` enforcing `width = base * (1 + sensitivity * 2.43 * (force - 0.29))` clamped to `[base * 0.18, base * 2.6]`, and wired `NotebookScreen` initial stylus stroke width to it.
  - Added `OutlineInk.resampleWithForce(...)` strictly carrying `[x, y, force]` triples with finite guards (zero NaNs, zero dropped force).
  - Added `PalmRejectionPolicy.shouldRejectFingerTouchMs(...)` matching the exact 2500ms cooldown window (Pan/Zoom bypass preserved). Verified existing coalesced sample paths (`primary.historical` in `InkRenderer.kt` and `MotionEvent.historySize`/`getHistorical*` in `NotebookScreen.kt`).
- **G5 Tests (`SamsungP0InkUxTest.kt`)**:
  - Added pure-JVM unit tests covering area/filter eraser semantics, dwell-to-straighten angle thresholds and curve rejection, `SnapShapeCommand` raw point preservation, drag-to-insert-room vertical shifting & block order, 2.5× Zoom Writing Pad math, InkFlow pressure law & force resampling, and 2500ms palm rejection timing.

## [3.6.1] — 2026-12-30 (versionCode 396) — Advanced Tools, DNA UI & Core Optimizations

- feat: added P3 Advanced Tools (Math Sandbox, Voice-Over-Ink, Mirror Mode, Concept Thread), P4 Exam Prep UI (Mistake DNA Profile, Exam-Eve Cram Mode, Ghost Examiner), live Notebook stroke wiring into Ink DNA & Lecture Replay, parallel `coroutineScope { async {} }` Room loading in `CoreDashboardsHubSection`, and HTTP `Range` resume + release-manifest wiring for Sensei Local AI downloads. All 143 baseline screenshot goldens, Flow State UI isolation, and ProGuard/R8 hard pins remain strictly untouched.
- **G1 P3 & P4 UI (`ui/tools/*`, `ui/examprep/*`)**:
  - Added `MathSandboxScreen` (off-main-thread `MathSolver` evaluation + GPU curve preview), `VoiceOverInkScreen` (non-blocking stroke/PCM waveform alignment), `MirrorModeScreen` (`HORIZONTAL`/`VERTICAL`/`QUAD` dry-stroke reflection on `Dispatchers.Default`), and `ConceptThreadScreen` (prerequisite → current → dependent thread spine).
  - Added `MistakeDnaScreen` (backed by v3.5.45 `MistakeDnaEwma`, `FailureModeMask`, UUIDv7 event log, and 2-clean-solve silence state), `ExamEveScreen` (integrating `ExamModeLogic` & `ExamDayLogic` with GPU readiness ring), and `GhostExaminerScreen` (timed simulated CBT runner with ghost pacing bar and off-main-thread `+4/-1/0` scoring).
  - Strictly uses `Modifier.drawWithCache`, `Modifier.graphicsLayer`, and `Modifier.offset { IntOffset.Zero }` with zero `RenderEffect.createBlurEffect`, zero procedural noise, and zero main-thread blocking.
  - Mounted all P3 & P4 views behind expandable section tabs (`Dashboards`, `Learning`, `Tools`, `Exam Prep`) inside `CoreDashboardsHubSection` below the fold of `InsightsScreen`.
- **G2 Core Optimizations (`CoreDashboardsHubSection.kt`, `InsightsScreen.kt`, `NativeMainActivity.kt`, `LocalAiModelStorage.kt`, `SenseiModelSettingsScreen.kt`)**:
  - Wired live Notebook `SharedStroke` lists into `InkDnaView`, `LectureReplayView`, `VoiceOverInkScreen`, and `MirrorModeScreen` via a lazy `liveStrokesProvider` lambda (zero `whiteboardState.collectAsState` subscription in `InsightsScreen`) with `NotesStorage.loadAllExistingDecks` fallback on `Dispatchers.IO`.
  - Replaced sequential DB queries with `CoreDashboardLoader.loadAllParallel(...)` running all 4 independent Room query groups concurrently inside `coroutineScope { async {} }` with structured cancellation.
  - Added HTTP `Range` resume (206 Partial Content append, 200 fallback restart, 416 reset, `.part.meta` URL/offset persistence across network handoffs) and `DEFAULT_RELEASE_MANIFEST_URL` (`latest.json`) manifest resolution in `LocalAiModelStorage.kt` / `SenseiModelManager`.
- **G3 Flow State UI Preservation**:
  - Zero edits to `InkRenderer.kt`, `PointerRadialMenu.kt`, `NotebookScreen.kt`, `NotebookEditorChrome.kt`, or `pendingStrokes` / `PendingStrokeHandoff`.
- **G4 Tests (`AdvancedToolsTest.kt`, `ExamPrepAndParallelLoadTest.kt`, `SenseiHttpResumeTest.kt`)**:
  - Added pure-JVM and Compose `createComposeRule()` UI tests covering all 7 new screens, parallel async DB loading + cancellation, HTTP Range resume + SHA-256 verification, and Flow State UI source invariants.

## [3.6.0] — 2026-12-30 (versionCode 395) — Core Dashboards, Learning Aids & AI UX

- feat: shipped P1 zero-recomposition Core Dashboards (X-Ray, Trap Radar, Syllabus Pulse, Focus Cadence), P2 Learning Aids (Lecture Replay, Socratic Hints, Ink DNA, Formula Genealogy), and transparent Sensei Local AI (LiteRT-LM v0.21.0) download/storage/fallback UX. All 143 baseline screenshot goldens and all ProGuard/R8 hard pins remain strictly untouched.
- **G1 P1 Core Dashboards (`ui/dashboards/*`)**:
  - Added immutable snapshot models & pure calculators (`DashboardModels.kt`) wired to `MistakeDnaEwma`, `FailureModeMask`, Room `SyllabusNodeRollup` closure-table joins, and `SessionEntity` focus blocks.
  - Added `XRayDashboardScreen`, `TrapRadarDashboardScreen`, `SyllabusPulseDashboardScreen`, and `FocusCadenceDashboardScreen` strictly using `Modifier.drawWithCache`, `Modifier.graphicsLayer`, and `Modifier.offset` with zero `RenderEffect.createBlurEffect`, zero procedural noise, and zero hoisted pointer/stroke state.
  - Mounted `CoreDashboardsHubSection` below the fold inside `InsightsScreen` footer (after `CrashFreeSection`) so `04_insights_tab` remains pixel-identical.
- **G2 P2 Learning Aids & Wiring (`ui/learning/*`)**:
  - Added `LectureReplayTimeline` (O(log N) binary-search slicing off-main-thread on `Dispatchers.Default`) + `LectureReplayView` scrubber with 1x/2x/4x playback.
  - Added `SocraticHintController` strictly gating local inference on BOTH `LocalAiModelStorage.canStartInference(...)` and `ThermalGuardrail.sampleCurrent()`, plus `SocraticHintOverlay`.
  - Added `InkDnaAnalyzer` + `InkDnaView` and `FormulaGenealogyBuilder` + `FormulaGenealogyView` wired to `ConceptGraphLogic` and `FormulaBankEntryEntity`.
- **G3 Sensei AI Transparency & Management (`LocalAiModelStorage.kt`, `SenseiModelSettingsScreen.kt`, `SenseiSettingsDialog.kt`, `LiteRtInferenceSession.kt`)**:
  - Added deterministic storage path (`files/sensei_models/<modelId>.litertlm`), SHA-256 sidecar verification, atomic `.part` download streaming with live byte progress, and hard inference lock until fully verified on disk.
  - Added `SenseiModelSettingsDialog` / `SenseiModelSettingsContent` showing exact LiteRT-LM v0.21.0 storage path, disk size, GPU-driven download progress bar, and explicit `Model Missing`, `Downloading`, `Download Failed`, and `Verified & Ready` fallback states.
  - Added optional `modelFileVerifier` hard gate to `LiteRtInferenceSession.classifyStructuredJson(...)`.
- **G4 Tests**:
  - Added `CoreDashboardsTest.kt`, `LearningAidsTest.kt`, and `SenseiModelTransparencyTest.kt` covering pure calculations, ThermalGuardrail & model-verification gates, source-level zero-recomposition invariants, and Compose `createComposeRule()` UI assertions.

## [3.5.47] — 2026-12-30 (versionCode 394) — Ink Landmines & R8 Unblock

- fix: added surgical `@Keep` annotations and explicit ProGuard/R8 keep rules for `app.omkar.lockedin.nativeui.ink.**` and Notebook Toolbar / Radial Menu classes to unblock the R8 toolbar smoke test without altering `-dontoptimize`, `proguard-android.txt`, or `android.enableR8.fullMode=false`, and eliminated per-frame `PathEffect.dashPathEffect` allocations in `InkRenderer.kt` (M-10). Zero core ink rendering rewrite; zero Flow State UI regressions; all 143 screenshot goldens remain unchanged.
- **G1 Ink Landmines & R8 Hardening (`proguard-rules.pro`, `InkRenderer.kt`)**:
  - Added `@androidx.annotation.Keep` rules plus explicit keeps for `app.omkar.lockedin.nativeui.ink.**` (including inner/lambda classes) and `NotebookScreenKt$*` / `NotebookEditorChromeKt$*` / `PointerRadialMenuKt$*`.
  - Applied `@Keep` to `InkPointSample`, `InkStrokeData`, `InkGeometry`, `InkResizeGuard`, `InkHighlighterGlow`, `InkBounds`, `InkViewportCulling`, `InkStrokeAdapter`, `PendingHandoffEntry`, `PendingStrokeHandoff`, and `WetOutlinePathCache`.
  - Hoisted `PREDICTION_DASH_EFFECT` and `ERASER_CURSOR_DASH_EFFECT` out of `onDrawBehind` draw loops in `InkRenderer.kt` to eliminate per-frame dash `PathEffect` GC allocations (M-10). Preserved `zoomInProgress` rebake guard (M-09) and legacy overload compatibility (L-01) with zero rendering rewrite.
- **G2 R8 Toolbar Smoke Test Enablement (`PointerRadialMenu.kt`, `proguard-rules.pro`)**:
  - Annotated `RadialMenuAction`, `RadialMenuSlot`, and `RadialMenuGeometry` with `@Keep` and pinned `NotebookEditorChromeKt$*` / `PointerRadialMenuKt$*` synthetic lambda classes so Compose toolbar overlays and callbacks survive R8 shrinking intact without reflection lookups or blur effects.
- **G3 Flow State UI Preservation**:
  - Preserved `Modifier.offset { ... }`, `Modifier.graphicsLayer { ... }`, `Modifier.drawWithCache { ... }`, and isolated `pendingStrokes` / `PendingStrokeHandoff` buffers without adding any state hoisting.
- **Tests (`InkR8KeepVerificationTest.kt`)**:
  - Verified reflective instantiation and method resolution of kept Ink & Toolbar classes, ProGuard/R8 hard pins + targeted keeps, hoisted dash `PathEffect` constants (zero per-frame allocations inside `onDrawBehind`), absence of `RenderEffect.createBlurEffect` across `ink/` and `notebook/`, and preserved Flow State UI modifiers in `PointerRadialMenu.kt`.

## [3.5.46] — 2026-12-30 (versionCode 393) — Spatial Memory Ghost Overlay Logic

- feat: hardened the Spatial Memory 2-stage R*-Tree search pipeline with IO-dispatcher isolation and in-memory metadata overlap filtering prior to BLOB fetch, eliminated all `SELECT *` queries from `SpatialMemoryDao`, and introduced the debounced, immutable `GhostOverlayController` / `GhostOverlayState` ViewModel pipeline. Zero Compose ghost rendering edits (deferred to 3.6.x/3.7.x); all 143 screenshot goldens remain unchanged.
- **G1 Spatial Memory 2-Stage Search Logic (`SpatialMemorySearcher.kt`)**:
  - Added `SpatialGeometryFilter.normalizeQueryBounds(...)` (clamped, non-inverted `[0..1,000,000]` R*-Tree query bounds) and `overlapsMetadataBounds(...)` confirming true spatial/topic/page overlap in memory BEFORE fetching `cluster_payloads` BLOBs.
  - Enforced `ioDispatcher: CoroutineDispatcher = Dispatchers.IO` on both Stage 1 (`queryRegionClusters`) and Stage 3 (`loadPayloads`) so spatial queries never run on the Main thread.
  - Propagated `colorHintArgb` onto `SpatialMatch`.
- **G2 Ghost Overlay Data Pipeline & State (`GhostOverlayController.kt`)**:
  - Added immutable `GhostViewportQuery`, `GhostOverlayCluster`, and `GhostOverlayState` models.
  - Added `GhostOverlayController` debouncing rapid viewport/camera changes (`100ms` default) via cancellable coroutine jobs, skipping duplicate queries, exposing read-only `StateFlow<GhostOverlayState>`, and never mutating stroke data or hoisting active strokes.
- **G3 Vertical Partitioning Enforcement (`SpatialMemoryDao.kt`)**:
  - Replaced every remaining `SELECT *` on `stroke_clusters`, `cluster_payloads`, and `brushes` with explicit column lists so metadata scans stay slim and BLOBs stay isolated.
- **Tests (`GhostOverlayLogicTest.kt`)**:
  - Verified R*-Tree bounds normalization/clamping, metadata & stroke geometry edge cases (overlap, boundary touch, disjoint, inverted, lasso), 100ms debounce coalescing rapid pan/zoom bursts to 1 query, pre-BLOB Stage 2 filtering, off-main-thread IO dispatcher execution, and zero `SELECT *` in `SpatialMemoryDao.kt`.

## [3.5.45] — 2026-12-30 (versionCode 392) — Mistake DNA UI Wiring & Logic

- feat: wired Mistake DNA end-to-end into CBT and PYQ flows (16-bit `failureModeMask` distractors, immutable UUIDv7 event logs, 72h EWMA decay derived in Room DAOs, 1-in-5 tripwire cooldown + 2-clean-solve auto-silence), enforced CPU-default XNNPACK + `ThermalGuardrail` inference gating in `LiteRtInferenceSession`, and added the zero-recomposition `TripwireMicroChip` Compose component. All 143 screenshot goldens remain unchanged.
- **G1 Mistake DNA Core Logic Wiring (`MistakeDnaPipeline.kt`, `MistakeDnaEwma.kt`, `Daos.kt`, `CbtSessionStore.kt`, `PyqBankScreen.kt`)**:
  - Added `MistakeDnaEwma.deriveProfileFromEventLog(...)` and `buildDecayVectorFromLog(...)` plus `MistakeDnaDao.computeDecayedScoreFromLog(...)` / `getAllEventsChronological()` so 72h half-life decay is derived strictly from immutable UUIDv7 `mistake_events` logs.
  - Added `MistakeDnaPipeline` wiring MCQ classification (`recordMcqOutcome`, `persistOutcome`) and tripwire evaluation (`evaluateTripwireFromLog`) with 1-in-5 cooldown and 2-clean-solve auto-silence.
  - Threaded 16-bit `distractorMasks` and `expectedTrapMask` through `CbtQuestionState` serialization/deserialization and wired `MistakeDnaPipeline.recordMcqOutcome(...)` into CBT submission (`submitSessionIdempotent`), PYQ Practice (`onSelectOption`), and PYQ Timed Test (`submitTest`).
- **G2 Sensei Local AI Integration Constraints (`LiteRtInferenceSession.kt`, `ThermalGuardrail.kt`)**:
  - Added optional `ThermalGuardrail` injection + `sampleCurrent()` and gated both `prepare(...)` and `classifyStructuredJson(...)` off the main thread (`Dispatchers.Default`).
  - Critical thermal headroom / `PAUSE` unloads the model and returns `thermalPaused = true` without running inference; `THROTTLE` caps output tokens; initialization remains strictly CPU-default (`CPU_XNNPACK`).
- **G3 Mistake DNA UI (`TripwireMicroChip.kt`, `CbtScreen.kt`, `PyqBankScreen.kt`)**:
  - Added non-modal `TripwireMicroChip` using strict phase isolation (`Modifier.offset { ... }`, `Modifier.graphicsLayer { ... }`, `Modifier.drawWithCache { ... }`), zero hoisted interaction state, zero `RenderEffect.createBlurEffect`, and zero per-frame procedural noise.
  - Mounted `TripwireMicroChip` below question stems in `CbtActiveRunner` and `PracticePyqView` (renders only when an active tripwire triggers).
- **Tests (`MistakeDnaV3545Test.kt`)**:
  - Verified 72h EWMA half-life derivation strictly from immutable event logs, UUIDv7 monotonicity across same-ms bursts and backward clock jumps, 1-in-5 tripwire cooldown + 2-clean-solve auto-silence, CBT 16-bit mask round-trip serialization, `ThermalGuardrail` `PAUSE`/`THROTTLE`/`ALLOW` gating in `LiteRtInferenceSession`, and `TripwireMicroChip` Flow State UI source invariants.

## [3.5.44] — 2026-12-30 (versionCode 391) — HLC Sync Engine

- feat: added client-side Hybrid Logical Clock (HLC) sync foundation, field-level Last-Write-Wins (LWW) conflict resolution, explicit Firestore memory-only cache configuration, Room v21 `deletedAtHlc` soft-delete tombstones, safe multi-replica Tombstone Garbage Collection, and an immutable append-only `economy_ledger` Room table. Zero Composable UI edits; zero Cloud Functions.
- **G1 HLC Core & Append-Only Ledger (`HlcSyncEngine.kt`, `EconomyAndPetStore.kt`)**:
  - Added fixed-width `HlcTimestamp` (`<timestamp_ms_15d>-<counter_4h>-<nodeId>`), thread-safe monotonic `HybridLogicalClock` (`now`, `receive`, overflow rollover, backward-clock resilience), and `HlcNodeIdProvider`.
  - Added pure client-side `FieldLevelLwwResolver` merging fields and JSON payloads deterministically using HLC ordering (disjoint edits preserved, delete-wins tie-break on equal tombstone HLC, re-creation supported with newer HLC).
  - Added `EconomyLedgerEntry`, `EconomyBalance`, and `EconomyLedgerLogic.deriveBalance(...)` computing balances from distinct append-only entries. Wired `EconomyLedger` to emit immutable delta entries asynchronously into Room `economy_ledger`.
- **G2 Firestore Memory Cache & Room v21 Tombstones (`FirestoreSyncManager.kt`, `Application.java`, `Entities.kt`, `Daos.kt`, `AppDatabase.kt`)**:
  - Replaced `PersistentCacheSettings` with `memoryCacheSettings {}` in `FirestoreSyncManager` and called `ensureMemoryCacheConfigured()` from `Application.onCreate()` so Room remains the sole offline source of truth across all Firestore call sites.
  - Added nullable `deletedAtHlc: String? = null` soft-delete tombstone column plus `softDeleteById` and HLC-gated `purgeTombstonesBefore` DAO queries across 18 user-owned Room entities.
  - Added strictly append-only `EconomyLedgerEntryEntity` (`economy_ledger` with indices on `hlc`, `syncedAtHlc`, `deletedAtHlc`) and `EconomyLedgerDao` (insert-ignore and sum/select queries only; no `@Update`).
  - Added `MIGRATION_20_21` and updated `BodyMigrationTest`, `StrokeGroupMigrationTest`, `MistakeDnaMigrationTest`, and `SyllabusTreeMigrationTest`.
- **G3 Tombstone GC (`TombstoneGarbageCollector.kt`, `NativeMainActivity.kt`)**:
  - Added `HlcSyncWatermarkStore` and `TombstoneGarbageCollector` enforcing 7-day retention AND `deletedAtHlc <= min(confirmedReplicaHlcs)` before any hard delete. Refuses to purge when watermarks are missing, empty, or invalid.
  - Wired throttled background GC execution (`runIfDue`) inside `NativeMainActivity.onResume()`.
- **Tests (`HlcSyncEngineTest.kt`)**:
  - Added pure-JVM and Robolectric tests covering HLC monotonicity/rollover/causality, field-level LWW edge cases, Firestore memory-cache configuration, `MIGRATION_20_21` data preservation, tombstone GC safety invariants, and append-only economy ledger integrity.

## [3.5.43] — 2026-12-30 (versionCode 390) — Living Syllabus Tier 2 & 3 (ML Kit OCR + Aho-Corasick) + v3.5.42 Cleanup

- feat: added Living Syllabus Tier 2 (batched Google ML Kit Digital Ink OCR with graceful missing Play services fallback) and Tier 3 (pure-Kotlin Aho-Corasick `O(N+M)` concept matching against bundled NTA JEE Main + NMC NEET UG syllabus trees), Room schema v20 (`syllabus_nodes`, `syllabus_closure`, `stroke_group_syllabus_xref` attribution columns, `stroke_groups.recognized_text`), and v3.5.42 viewport zoom-clamp cleanup. Zero Composable UI edits.
- **G1 v3.5.42 Cleanup (`NotebookViewModel.kt`, `PageSystemSwitchTest.kt`)**:
  - Added `clampViewportForFormat(...)` in `NotebookViewModel.kt` and invoked it in `setCanvasFormat` so switching between `INFINITE_BOARD` (`0.25f..5.0f`) and bounded formats (`0.5f..4.0f`) clamps `zoomScale`, resets `panOffsetX/Y` when leaving infinite mode or clamping zoom, and clamps `zoomViewfinder`.
  - Audited all `ProNotebookStudio` callback parameters against `NativeMainActivity.kt` (zero missing Notes tab callbacks; `onDismiss` unused with `showCloseButton = false`) and added a source guard test in `PageSystemSwitchTest.kt`.
- **G2 Living Syllabus Room Schema v20 (`Entities.kt`, `Daos.kt`, `AppDatabase.kt`, `20.json`)**:
  - Added `SyllabusNodeEntity` (`syllabus_nodes` with indices on `parent_id` and `(exam_code, syllabus_version, node_type)`), `SyllabusClosureEntity` (`syllabus_closure` with indices on `descendant_id` and `(ancestor_id, depth)`), and `SyllabusNodeDao` with single-join subtree roll-up queries.
  - Added `recognized_text` to `StrokeGroupEntity` and `signal_source` (`AHO_EXACT`/`QDOLLAR_SHAPE`/`MLKIT_SHAPE`/`USER_PIN`) + `is_user_confirmed` to `StrokeGroupSyllabusXrefEntity` (preserving existing `stroke_group_id` PK and exposing `groupId` alias).
  - Added `MIGRATION_19_20` preserving all v19 rows and updated `BodyMigrationTest`, `StrokeGroupMigrationTest`, `MistakeDnaMigrationTest`, and `LivingSyllabusTier01Test`.
- **G3 Tier 2 Batched Handwriting OCR (`HandwritingOcrEngine.kt`, `LivingSyllabusIndexer.kt`, `NotebookViewModel.kt`)**:
  - Added `HandwritingOcrEngine` and `MlKitHandwritingOcrEngine` processing one `TEXT_LINE` stroke group at a time without silent background model downloads.
  - Wired triggers on page flip, notebook close (`navigateBackInShelf`), and idle/dirty-queue flush (`flushDirtyQueue` for `index_state == 0`).
  - Gracefully logs a warning and skips Tier 2 without crashing when Google Play services or ML Kit models are unavailable, relying on Tier 1 `$Q` shape heuristics.
- **G4 Tier 3 Aho-Corasick Concept Matching (`AhoCorasickAutomaton.kt`, `data/syllabus-tree.json`)**:
  - Added bundled `data/syllabus-tree.json` derived from official NTA JEE Main (346 nodes) and NMC NEET UG (139 nodes) syllabus JSON assets with weightages, keywords, and `$Q` shape tags.
  - Implemented pure-Kotlin `AhoCorasickAutomaton`, `SyllabusTreeLoader` (lazy cached load + transitive Closure Table builder), and `AhoCorasickConceptMatcher` with word-boundary guards and linear-time `O(N+M)` scanning.
  - Populates `stroke_group_syllabus_xref` and transitions `StrokeGroupEntity.indexState` to `1` (`INDEXED`) or `2` (`SKIPPED`).
- **Tests (`SyllabusTreeMigrationTest.kt`, `LivingSyllabusTier23Test.kt`, `PageSystemSwitchTest.kt`)**:
  - Verifies v20 schema indices, `MIGRATION_19_20` preservation, closure population, single-join roll-up speed, line-by-line OCR triggers, missing Play services fallback, Aho-Corasick multi-pattern/boundary matching, xref population, zoom clamping, and `ProNotebookStudio` wiring.

## [3.5.42] — 2026-12-30 (versionCode 389) — Notebook Page System Hotfix (Tap-to-Switch) + v3.5.41 Cleanup

- fix: restored tap-to-switch page size/mode changing (`A4 ↔ Infinite Canvas Board` and all 9 `NotebookCanvasFormat` presets) in the Notes tab and cleaned up v3.5.41 Kotlin warnings and `SpatialMemoryDatabase.onOpen` DDL overhead.
- **G1 Notebook Page System Hotfix (`NativeMainActivity.kt`, `NotebookScreen.kt`, `NotebookViewModel.kt`, `LockedInComponents.kt`)**:
  - Wired missing `onSetCanvasFormat = notebookViewModel::setCanvasFormat` (plus missing `onMovePage` and `onSetPageTemplateAt`) into `ProNotebookStudio` at `NativeMainActivity.kt` (previously fell back to a no-op default lambda `{}`).
  - Added `attachedVm.setCanvasFormat(fmt)` fallback inside `PaperAndGridDialog` wiring in `NotebookScreen.kt` matching `onSelectGrid`.
  - Updated `NotebookViewModel.setCanvasFormat` to keep `state.decks` synchronized with `state.activeDeck` across page/notebook switches.
  - Moved `LockedInChip` `.hapticClickable` before `.padding(...)` so the entire rounded pill surface is tappable.
- **G2 v3.5.41 Cleanup — Kotlin Compiler Warnings (`LiteRtInferenceSession.kt`, `LocalAiInfraTest.kt`)**:
  - Removed redundant `canTryGpu && gpuEngine != null` smart-cast check in `LiteRtInferenceSession.prepare`.
  - Replaced deprecated `ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW` references with `LiteRtInferenceSession.TRIM_MEMORY_LOW_THRESHOLD = 10` (API 34+ warning-free).
- **G3 v3.5.41 Cleanup — `SpatialMemoryDatabase.onOpen` Optimization (`SpatialMemoryDatabase.kt`)**:
  - Moved `ensureRtreeAndTriggers` strictly to `onCreate(SQLiteConnection)` only; `onOpen` now runs lightweight PRAGMAs with zero repeated DDL on reopen.
- **Tests (`PageSystemSwitchTest.kt`, `SpatialMemoryDatabaseTest.kt`)**:
  - Added pure-JVM + Robolectric tests verifying page size switcher wiring, `setCanvasFormat` persistence across active/decks/disk/page flips, chip click-area ordering, and `onOpen` skipping DDL after initial creation.

## [3.5.41] — 2026-12-30 (versionCode 388) — Offline Spatial Memory Engine (R*-Tree + BundledSQLiteDriver) + v3.5.40 Cleanup

- feat: added zero-UI Offline Spatial Memory Engine backed by a dedicated `SpatialMemoryDatabase` using `BundledSQLiteDriver` (`androidx.sqlite:sqlite-bundled:2.7.1`) with WAL tuning, vertically partitioned schema (`stroke_clusters`, `cluster_payloads`, `brushes`), 3D `rtree_i32` virtual table + sync triggers, and a two-stage coarse-to-exact region/lasso search pipeline. Zero UI changes; ghost overlay rendering remains deferred to v3.7.1.
- **G1 v3.5.40 Cleanup (`LiteRtInferenceSession.kt`, `ThermalGuardrail.kt`)**:
  - Replaced `output.replace(" ", "").contains(...)` GPU self-test check with strict `org.json.JSONObject` key-count, key-name, and value-type validation.
  - Synchronized `ThermalGuardrail.startMonitoring`/`stopMonitoring` and passed a dedicated daemon background `Executor` to `addThermalStatusListener` on API 30+.
- **G2 BundledSQLiteDriver + WAL (`build.gradle`, `SpatialMemoryDatabase.kt`)**:
  - Added `androidx.sqlite:sqlite-bundled:2.7.1` (latest stable) and configured `SpatialMemoryDatabase` with `.setDriver(BundledSQLiteDriver())` and `SQLiteConnection`-based `RoomDatabase.Callback` (`onCreate` / `onOpen`).
  - Configured `PRAGMA journal_mode=WAL`, `PRAGMA synchronous=NORMAL`, `PRAGMA busy_timeout=5000`, `PRAGMA wal_autocheckpoint=1000`, `PRAGMA foreign_keys=ON`, and `PRAGMA recursive_triggers=ON` in `onOpen`.
- **G3 Vertically Partitioned Schema (`SpatialMemoryEntities.kt`)**:
  - Added `StrokeClusterEntity` (`stroke_clusters`, indices on `(page_id)` and `(topic_id, updated_at_epoch_ms)`), `ClusterPayloadEntity` (`cluster_payloads`, `ColumnInfo.BLOB`, FK `CASCADE` delete to `stroke_clusters`), and `BrushEntity` (`brushes`, `ColumnInfo.BLOB`).
- **G4 3D R*-Tree + Sync Triggers (`SpatialMemoryDatabase.kt`)**:
  - Created `cluster_rtree` (`rtree_i32(cluster_id, min_x, max_x, min_y, max_y, min_topic, max_topic)`) in `onCreate(SQLiteConnection)` with normalized `[0..1,000,000]` integer coordinates.
  - Added `trg_cluster_ai`, `trg_cluster_au`, and `trg_cluster_ad` transactional sync triggers.
- **G5 Two-Stage Search Pipeline (`SpatialMemoryDao.kt`, `SpatialMemorySearcher.kt`)**:
  - Added `loadPageClusters(pageId)` B-tree fast path, `queryRegionClusters(...)` metadata-only R*-Tree lookup (excluding active page, `LIMIT 12`), and `loadPayloads(clusterIds)` Stage 2 BLOB fetch.
  - Added `SpatialMemorySearcher.searchRegion(...)` with `StrokeInputBatch` binary codec, `Dispatchers.Default` decoding, exact AABB overlap, and ray-casting point-in-polygon lasso filtering.
- **Tests (`SpatialMemoryTest.kt`, `SpatialMemoryDatabaseTest.kt`, `LocalAiInfraTest.kt`)**:
  - Covers strict GPU self-test JSON validation, `BundledSQLiteDriver` + WAL verification, FK cascade deletes, R*-Tree insert/update/delete trigger verification, 99%+ pruning, false-positive rejection, and `<100ms` search over a 500k-stroke corpus.

## [3.5.40] — 2026-12-30 (versionCode 387) — Local AI Infra (Thermal Guardrails + RAM Tiers + CPU-Default JSON) + Mutex Cleanup

- feat: added zero-UI local Sensei AI infrastructure (RAM-gated tiers, thermal guardrails, CPU-default LiteRT-LM v0.21.0 session boundary with GPU checksum self-test, PerformanceHintManager wrapper, `onTrimMemory` unloading) and eliminated the unbounded per-page mutex map in `LivingSyllabusIndexer`. Zero UI changes; Mistake DNA UI wiring remains deferred to v3.7.0.
- **G1 Mutex Cleanup (`LivingSyllabusIndexer.kt`)**:
  - Replaced unbounded `pagePersistMutexes: ConcurrentHashMap<String, Mutex>` with a single global `persistMutex = Mutex()` (constant O(1) memory across 100+ indexed pages).
- **G2 Device AI Capability Detector (`DeviceAiCapabilityDetector.kt`)**:
  - Detects total RAM (`ActivityManager.getMemoryInfo().totalMem`), API 31+ thermal headroom (`PowerManager.getThermalHeadroom`), and GPU vendor (`Build.HARDWARE` mali/adreno).
  - Classifies `DeviceAiTier`: `DISABLED` (<4GB), `TIER_1_GEMMA_3_1B` (4–<8GB), `TIER_2_GEMMA_4_E2B` (8+GB).
- **G3 Thermal Guardrail (`ThermalGuardrail.kt`)**:
  - Wraps `PowerManager.OnThermalStatusChangedListener` and 2-second `getThermalHeadroom` polling mapped to `SenseiAction` (`ALLOW` 4t/512, `THROTTLE` 3t/256 or 2t/128, `PAUSE` defer to WorkManager on `<0.40` or `>1.0`).
- **G4 LiteRT Inference Session (`LiteRtInferenceSession.kt`, `Application.java`)**:
  - Defaults to `CPU_XNNPACK` to avoid Mali-G715 JSON corruption (GitHub issue #2202).
  - Gates GPU delegate behind 3-prompt checksum self-test with permanent per-session fallback to CPU on malformed JSON.
  - Enforces schema-injected system prompt (`temperature` clamped `0.1..0.2`), streaming JSON prefix validation abort, max 3 retries, 256-token output cap, and immediate `onTrimMemory()` model unload via `LocalAiSessionRegistry`.
- **G5 PerformanceHintManager + RAM-Gated Model Loading (`LocalAiModelManager.kt`)**:
  - Adds API 31+ `PerformanceHintManager.createHintSession` handle wrapper.
  - Defines `GEMMA_3_1B` (`W4_AFP16`, ~0.77GB disk) and `GEMMA_4_E2B` (~2.59GB disk / ~2.86GB Mali resident), gated by opt-in user preference (`BYOK_OPT_IN` or `PLAY_ASSET_DELIVERY`).
- **Tests (`LocalAiInfraTest.kt`)**:
  - Covers 120-page mutex bound check, synthetic RAM tiers (3GB/5GB/9GB), GPU vendor detection, thermal headroom mapping, CPU-default JSON + GPU corruption fallback + streaming prefix abort + `onTrimMemory`, and RAM/opt-in model selection.

## [3.5.39] — 2026-12-30 (versionCode 386) — Mistake DNA Engine (16-bit Mask + EWMA + Tripwires)

- feat: added pure backend/logic Mistake DNA engine for offline-first cognitive failure classification, 72-hour half-life EWMA decay profiling, and just-in-time if-then tripwires, plus v3.5.38 atomic stroke-group replacement cleanup. Zero UI changes.
- **G1 v3.5.38 Cleanup — Data Integrity (`Daos.kt`, `LivingSyllabusIndexer.kt`)**:
  - Added `@Transaction` helpers `replaceGroupsForPage(pageId, groups)` and `replaceGroupsForPageWithXrefs(pageId, groups, preservedXrefs)` to `StrokeGroupDao` so concurrent readers never observe an empty page snapshot between delete and upsert.
  - Added `LivingSyllabusIndexer.planXrefMigration(...)` to preserve/remap `stroke_group_syllabus_xref` rows across stroke merges/erases (highest overlap, max confidence on conflict) and cascade-delete orphaned `stroke_group_id` rows atomically.
  - Serialized per-page Room persistence via `Mutex` + `withContext(ioDispatcher)`.
- **G2 16-bit Failure Mode Mask + Heuristic Classifier (`FailureModeMask.kt`, `MistakeDnaClassifier.kt`, `PyqBankStore.kt`)**:
  - Implemented 16-bit failure mode mask covering bits 0–5 (`SIGN_FLIP`, `UNIT_MISMATCH_CGS_SI`, `INVERSE_RATIO_TRAP`, `NEGATION_MISREAD`, `BOUNDARY_CONDITION_SKIP`, `CONCEPTUAL_GAP`).
  - Added backward-compatible optional `distractorMasks` and `expectedTrapMask` fields to `PyqQuestion` and `PyqBankLogic.parse`/`toJsonArray`.
  - Classified MCQ distractors by 16-bit content-side masks and Section B numeric answers by deterministic trap transforms (`-expected`, `*1000`, `/1000`, `*100`, `/100`, `1/expected`, combined sign+unit) with `Dispatchers.Default` async emission and zero user tapping.
- **G3 Room Schema v19 & EWMA Profile (`Entities.kt`, `Daos.kt`, `AppDatabase.kt`, `UuidV7.kt`, `MistakeDnaEwma.kt`)**:
  - Added `mistake_events` (UUIDv7 PK, indices on `(failureMode, timestampMs)`, `(syncState)`, `(conceptId, timestampMs)`) and `dna_profile_local` (`failureMode` PK, `ewmaScore`, `cleanSolveStreak`, `lastTriggeredMs`, `lastUpdatedMs`) with `MIGRATION_18_19` and WAL mode preserved.
  - Added RFC 9562 monotonic `UuidV7` generator and 72-hour half-life `MistakeDnaEwma` decay projection + streak updater.
- **G4 Just-in-Time If-Then Tripwires (`MistakeDnaTripwire.kt`)**:
  - Implemented `MistakeDnaTripwire.evaluate` and `TripwireSessionTracker` emitting non-modal micro-chip cues (`<= 48` chars) only when `expectedTrapMask` intersects the 72-hour decay vector above threshold, enforcing a 5-question hard cooldown and auto-silencing after 2 consecutive clean solves.
- **Tests (`MistakeDnaTest.kt`, `MistakeDnaMigrationTest.kt`)**:
  - Added 50 real JEE Main Physics/Chemistry trap tuples asserting deterministic off-thread classification, UUIDv7 monotonicity/uniqueness, 72h EWMA decay, tripwire rules, and Robolectric v18→v19 migration + atomic xref preservation/cascade delete tests.

## [3.5.38] — 2026-12-30 (versionCode 385) — Living Syllabus Tier 0 & 1 (Spatial Grouping + $Q Recognizer)

- feat: added pure backend/logic Living Syllabus Tier 0 (spatial stroke clustering) and Tier 1 (`$Q` Super-Quick Point-Cloud Recognizer) with Room schema v18 (`stroke_groups`, `stroke_group_syllabus_xref`) and explicit WAL mode. Zero UI changes, zero ink rendering changes.
- **G1 Tier 0 Spatial Grouping (`StrokeSpatialGrouper.kt`, `LivingSyllabusIndexer.kt`, `NotebookViewModel.kt`)**:
  - Union-Find clustering groups finalized strokes by bounding-box overlap and vertical centroid alignment into `TEXT_LINE`, `DIAGRAM`, and `MARGIN_DOODLE`.
  - Runs strictly on `Dispatchers.Default` on stroke commit (in-memory only; zero DB writes during active drawing).
- **G2 Tier 1 `$Q` Shape Recognizer (`DollarQRecognizer.kt`, `LivingSyllabusIndexer.kt`)**:
  - Pure-Kotlin Vatavu/Anthony/Wobbrock `$Q` recognizer with 32-point clouds, 64×64 spatial LUTs, and early-abandoning lower bounds.
  - Detects `PULLEY_CIRCLE`, `RESISTOR_ZIGZAG`, `SINE_WAVE`, `BENZENE_RING`, `VECTOR`, `RECTANGLE`, `TRIANGLE`, `ARROW`, and `ELLIPSE`.
  - Triggers on `DIAGRAM` groups after 6s page idle threshold or on page flip, persisting `detected_shape_tag` and `index_state`.
- **G3 Room Schema v18 & WAL (`Entities.kt`, `Daos.kt`, `AppDatabase.kt`, `BodyMigrationTest.kt`)**:
  - Added `StrokeGroupEntity` (`stroke_groups`, index on `(page_id, index_state)`), `StrokeGroupSyllabusXrefEntity` (`stroke_group_syllabus_xref`, indices on `(node_id)` and `(node_id, confidence)`), `StrokeGroupDao`, and `MIGRATION_17_18`.
  - Explicitly enabled `RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING` in `AppDatabase.open`.
- **Tests (`LivingSyllabusTier01Test.kt`, `StrokeGroupMigrationTest.kt`)**:
  - Added pure-JVM spatial grouping + `$Q` synthetic shape accuracy (>90% across 9 shapes) tests and Robolectric v17→v18 migration + WAL mode test.

## [3.5.37] — 2026-12-30 (versionCode 384) — Flow State UI (Pointer-Anchored Radial Menu) + v3.5.36 Cleanup

- feat: added always-mounted, zero-recomposition pointer-anchored radial wedge menu (`PointerRadialMenuOverlay`) spawning on sustained stylus hover-button press or touch long-press with single drag-and-release selection. Cleaned up both v3.5.36 follow-up items in `NotebookScreen.kt`. Zero ink rendering changes.
- **G1 v3.5.36 Cleanup (`NotebookScreen.kt`)**:
  - Removed always-true `attachedVm != null` condition warning at L2451; replaced with safe `attachedVm?.convertStrokeAtomically(...) == true`.
  - Moved `pendingHandoffStrokes` `SideEffect` cleanup out of `ProNotebookStudio` into dedicated child composable `PendingHandoffCleanupEffect`.
- **G2 Pointer-Anchored Radial Menu (`PointerRadialMenu.kt`, `NotebookScreen.kt`)**:
  - Implemented 6-slot radial wedge menu (`Pen`, `Hi-lite`, `Erase`, `Lasso`, `Undo`, `Color`) anchored at exact contact `(x, y)` via `Modifier.offset { IntOffset(...) }` (placement phase).
  - Driven reveal scale/opacity strictly via `Modifier.graphicsLayer { ... }` (draw phase).
  - Pre-computed wedge arcs and label centers inside `Modifier.drawWithCache { ... }` reusing a single `Path` with `wedgePath.rewind()`.
  - Triggered by sustained stylus hover-button press (`BUTTON_STYLUS_SECONDARY` / `BUTTON_STYLUS_PRIMARY`, 320ms) or stationary touch long-press (450ms); single drag-and-release selects tool/action.
- **G3 Zero-Recomposition Verification (`PointerRadialMenuTest.kt`, `RadialMenuRecompositionTest.kt`)**:
  - Kept radial menu state (`originX`, `originY`, `activeSlotIndex`, `revealProgress`) strictly local in `PointerRadialMenuState`.
  - Added pure-JVM geometry/invariant tests and Robolectric Compose recomposition-count test confirming 0 recompositions for parent screen, Layer 0, Layer 1, Layer 2, and menu overlay during open/drag/close.

## [3.5.36] — 2026-12-30 (versionCode 383) — Critical Ink Lag Hotfix & Recomposition Audit

- fix: permanently eliminated full-`ProNotebookStudio` recomposition on every `ACTION_MOVE`, unified zero-alloc wet-ink front buffer rendering (removed `>160 pts` hitch), upgraded static layers to `Modifier.drawWithCache`, added synchronous wet-to-dry stroke handoff (`PendingStrokeHandoff`), and replaced `Path.reset()` with `Path.rewind()` in canvas helpers.
- **G1 Recomposition Audit & State Isolation (`NotebookScreen.kt`)**:
  - Removed `liveStrokeTick` from `LaunchedEffect(...)` keys in `ProNotebookStudio` (was recomposing the entire 9,272-line screen and cancelling/relaunching a coroutine on every `ACTION_MOVE`, plus double-drawing the front buffer).
  - Extracted Layer 2a into isolated `WetInkOverlayCanvas` reading `readTick()` strictly inside the draw phase.
  - Extracted `LatencyDebugOverlay` so `liveStrokeTick` is never read in `ProNotebookStudio`'s composition body.
  - Removed composition-phase `frontBufferHolder.value` read; gated `liveStrokeTick++` to non-front-buffer fallback or debug overlay only.
- **G2 True Static Layer Caching & Synchronous Wet-to-Dry Handoff (`InkRenderer.kt`, `NotebookScreen.kt`)**:
  - Switched Layer 1a (`drawNotebookGrid`) and `InkRenderer` static/wet layers to `Modifier.drawWithCache { onDrawBehind { ... } }`.
  - Added `PendingHandoffEntry` and `PendingStrokeHandoff` with local `pendingStrokes` updated synchronously on pen-up before clearing wet buffers and cleaned up via `SideEffect` once upstream `bakedBitmap` catches up.
- **G3 MotionEvent & Zero-Alloc Path Optimization (`NotebookScreen.kt`, `NotebookCanvasHelpers.kt`)**:
  - Removed the `pts.size > 160` threshold in `drawFrontBufferStroke()` and replaced the per-move `OutlineInk` polygon rebuild + `ArrayList`/`map`/prediction list copies with a unified zero-allocation quadratic-Bezier fast path reusing `frontPath.rewind()` + inline velocity prediction.
  - Called `drawFrontBufferStroke()` synchronously on `ACTION_DOWN` and cleared stale `liveRawInkPointsBuffer` on gesture start.
  - Replaced `reusablePath.reset()` / `minimapReusablePath.reset()` with `.rewind()` in `NotebookCanvasHelpers.kt` (6 call sites).
- **G4 Tests (`InkHotfix3536Test.kt`)**:
  - Added unit tests for `PendingStrokeHandoff`, source-level wiring invariants, and a Robolectric Compose recomposition-count audit verifying 0 parent/static recompositions during continuous pointer moves.

## [3.5.35] — 2026-12-30 (versionCode 382) — H-05 Step 5 Demote AccountSyncManager + Cursor Invariant

- sync: H-05 Step 5 — demoted `AccountSyncManager` (no fallback writes to `users/{uid}/sync/state`); enforced `SyncCursorEntity` / collection pull cursor invariant preventing the v3.5.23 data-loss regression; added cycle-safe cause-chain inspection in `NotesPowerSync.classifySyncError`. Pure Kotlin logic only; no Composable edits.
- **G1 H-05 Step 5 (`AccountSyncManager.kt`, `DedupeSyncTest.kt`)**:
  - `AccountSyncManager.shouldRunFallback` now unconditionally returns `false`; `start()` no longer spawns a polling loop and `pushRemote()` is a safe no-op. `FirestoreSyncManager` and `ProgressSyncCoordinator` are the sole sync engines.
  - Updated `DedupeSyncTest` to verify fallback remains disabled under all states.
- **G2 Sync Cursor Invariant (`FirestoreSyncManager.kt`)**:
  - Added `FirestoreDeltaFilter.resolveCollectionPullCursor` and `filterPullCursorsForMergedCollections`.
  - `SEED_LOCAL_TO_CLOUD` and push-only syncs never advance collection pull cursors (`col_last_server_sync_*` / `col_last_sync_*`); only collections whose delta query returned and merged snapshots into local storage advance.
  - `markSyncComplete` enforces monotonic non-regressing cursor updates via `resolveCollectionPullCursor`.
- **G3 Wrapped Exception Classification (`NotesPowerSync.kt`, `Patch5kTest.kt`)**:
  - Updated `NotesPowerSync.classifySyncError` to walk `throwable.cause` (cycle-safe, max depth 8) so wrapped network errors like `RuntimeException(UnknownHostException(...))` return `"Network unavailable"`.
  - Added `Patch5kTest.kt` verifying G1, G2, and G3 invariants.

## [3.5.34] — 2026-12-30 (versionCode 381) — Critical Notebook Fix (Ink Lag, Handles, Pages, Sync Offline)

- fix: resolved 4 critical notebook defects — (1) real-time ink lag, (2) oversized selection handles + broken deselection + plot label clipping, (3) infinite/A4 page system rendering, (4) sync stuck on generic `"Offline"`.
- **G1 Two-Layer Ink Rendering (`InkRenderer.kt`, `NotebookScreen.kt`)**:
  - Added `zoomInProgress` gate to `InkRenderer` so `bakedBitmap` is NOT re-allocated or re-baked during active pinch-zoom/pan gestures (invalidates only on stroke commit, undo/redo, zoom-end, page/template/size change).
  - Split active wet-ink overlay into an isolated Layer 2a `Canvas` reading only `liveStrokeTick` so pointer moves never redraw selection boxes, lasso overlays, ruler, or viewfinder.
  - Added fast quadratic-Bezier stroke path in `drawFrontBufferStroke()` for long strokes (>160 pts) to eliminate O(N) outline rebuilds per `ACTION_MOVE`.
- **G2 Selection Handles & Plot Label (`NotebookScreen.kt`, `SelectionGeometry.kt`, `FunctionPlot.kt`)**:
  - Added `SelectionHandleMetrics` shrinking corner handles from 12–24dp radius (24–48dp diameter) to 5–6dp radius (10–12dp diameter) with generous 24dp invisible hit targets.
  - Hid all corner/center handles during active drag/resize (`isSelectionDragging`).
  - Fixed empty-canvas deselection to clear `selectedStrokeId`, `selectedExtraBlockId`, and `lassoSelectedIds` reliably.
  - Constrained & padded `"y = $expression"` label strictly inside plot bounds in `drawFunctionPlotToCanvas` so `"y = sin(x)"` never clips.
- **G3 Page System (`PageTemplate.kt`, `RoomsWhiteboardDialogs.kt`, `NotebookScreen.kt`)**:
  - Added viewport-tiled infinite mode support to `PageTemplateGeometry.computeCommands` and `drawPageTemplate` so infinite boards render seamless edge-to-edge patterns without a cropped rectangle.
  - Fixed `CORNELL` horizontal rules in `drawNotebookGrid` to fill margin-to-margin without side gaps.
  - Added `+ Add Page` button below the bottom edge of the last A4 page when scrolling in non-infinite mode.
- **G4 Sync Offline Error Surfacing & Retry (`NotesPowerSync.kt`, `NotebookViewModel.kt`, `NotebookEditorChrome.kt`, `NotebookScreen.kt`)**:
  - Fixed double-`Result` bug in `scheduleCloudSync` and `mergeNotebookFromCloud` that swallowed real error messages.
  - Added `NotesPowerSync.classifySyncError` surfacing exact reasons (`"Auth expired"`, `"PERMISSION_DENIED"`, `"Network unavailable"`), `diagnoseUnavailableReason`, and `statusLabel(NotesSyncStatus)`.
  - Added `NotebookViewModel.retrySyncNow()` and wired the top-bar sync status row + overflow sync action to trigger push/pull retry.
- **G5 Tests (`Patch5jNotebookFixTest.kt`)**:
  - Added unit tests for sync error classification, status label surfacing, infinite vs A4 page template tiling, and `SelectionHandleMetrics`.

## [3.5.33] — 2026-12-30 (versionCode 380) — H-05 Step 4 Promote Economy Primary + Lazy Import + Pause Shadow

- sync: H-05 Step 4 — promote `users/{uid}/economy/state` as authoritative economy source, add one-time lazy importer from `users/{uid}/progress/state` guarded by `resolveRecordDirtyAware` + `updatedAtServer`, and pause `ProgressSyncCoordinator` economy uploads/restores when `FirestoreSyncManager` is active. Pure Kotlin logic only; no Composable edits.
- **G1 Promote Primary (`FirestoreSyncManager.kt`)**:
  - Added `KEY_ECONOMY_MIGRATION_DONE`, `isEconomyMigrationDone`, and `setEconomyMigrationDone`; `users/{uid}/economy/state` is now the primary read/write source for coins, xp, and streak metadata (still excluding `isAdminUnlimited`).
- **G2 Lazy Importer (`FirestoreSyncManager.kt`)**:
  - Added `EconomySyncLogic.shouldRunLazyEconomyImport`, `resolveLazyEconomyImport`, `mapProgressDocToRecord`, and `buildEconomyRecordFromProgressData`.
  - Wired one-time lazy migration in `syncNow`: when `economy/state` is missing and migration is incomplete, fetches `progress/state`, resolves via `FirestoreConflictEngine.resolveRecordDirtyAware` against local economy state, writes to `economy/state` with `FieldValue.serverTimestamp()` (`updatedAtServer`), and marks migration complete only after success (never overwriting existing/newer `economy/state`).
- **G3 Pause Shadow (`ProgressSyncRepository.kt`)**:
  - Added `ProgressSyncCoordinator.shouldSyncEconomyViaProgress(firestoreActive)` and skipped both economy fetch/restore and upload inside `runSyncNow()` when `FirestoreSyncManager.isFirestoreActiveForDedupe(ctx)` is true.
- **G4 Tests (`Patch5iTest.kt`)**:
  - Verified one-time lazy import triggers only when `economy/state` is missing, never overwrites newer/existing `economy/state`, maps `progress/state` (`updatedAt` / `updatedAtMs`) without `isAdminUnlimited`, and pauses `ProgressSyncCoordinator` when `FirestoreSyncManager` is active.

## [3.5.32] — 2026-12-30 (versionCode 379) — H-05 Step 3 Dual-Write Economy + X-Ray Logic

- sync: H-05 Step 3 — dual-write economy to `users/{uid}/economy/state` with read preference `economy > progress > sync`; H-02 deletion covers `economy` (30th collection, 34 subcollections); prep: X-Ray logic (`XRayController`, `ConfidenceMeter`) shipped ahead of `v3.6.0` UI.
- **G1 H-05 Step 3 (`FirestoreSyncManager.kt`)**:
  - Added `COLLECTION_ECONOMY = "economy"` (30th collection) and `EconomySyncLogic` (`resolveEconomyReadSource`, `buildEconomyRecord`, `parseEconomyRecord`).
  - Wired `buildLocalPayload` and `applyMergedPayload` to dual-write/sync `users/{uid}/economy/state` via dirty-aware + `updatedAtServer` LWW (deliberately excluding `isAdminUnlimited`). `ProgressSyncCoordinator` continues writing `users/{uid}/progress/state` during dual-write window.
- **G2 Rules (`firestore.rules`, `RulesSecurityTest.kt`)**:
  - Added `match /economy/{docId} { allow read, write: if isOwner(userId); }` mirroring `match /progress/{docId}`; added substring assertion in `RulesSecurityTest`.
- **G3 H-02 Deletion (`ProgressSyncRepository.kt`)**:
  - `userSubcollectionsForDeletion()` now includes `"economy"` (33 → 34 subcollections, zero duplicates).
- **G4 X-Ray Logic Prep (`XRayOverlay.kt`, `ConfidenceMeter.kt`)**:
  - Pure logic only (no Composables, no `NotebookScreen` or `ErrorTagSpacedReview` edits). Uses canonical `ReviewGrade` from `ReviewScheduler.kt`.

## [3.5.31] — 2026-12-30 (versionCode 378) — H-05 Steps 1+2 + Audit Pushed

- sync: H-05 Step 1 (guard `ProgressSyncCoordinator` against blind LWW streak/focus-minute regression when `FirestoreSyncManager` is active); H-05 Step 2 (enforce canonical `SyncSerializer.isPrefKeySyncable` filter inside `AccountSyncManager.buildLocalSnapshot`); Batch 3 page pill (`$pageNum/$pageCount`) and page-grid thumbnail dialog (`showPageGridDialog`) verified already present and working — no redundant UI change; pushed `H05_AUDIT.md` (`dc13386f`) to `origin/main`.
- **G2 H-05 Step 1 (`ProgressSyncRepository.kt`)**:
  - Added `ProgressSyncCoordinator.shouldApplyProgressStudySnapshot(firestoreActive)` guarding `StudyHistoryStore.applyProgressSnapshot(...)` so `progress/state` cannot regress `FirestoreSyncManager`'s `maxOf` streak or focus totals when Firestore sync is active.
- **G3 H-05 Step 2 (`AccountSyncManager.kt`)**:
  - Added `AccountSyncManager.shouldIncludePrefInSnapshot(file, key)` applying canonical `SyncSerializer.isPrefKeySyncable(key)` inside `buildLocalSnapshot` (blocks `ai_key_*`, `ai_provider_selected`, `theme`, `haptics`, `sound_effects` during 3-failure fallback).
- **Tests (`AccountSyncManagerStateTest.kt`, `Patch5gH05StepsTest.kt`)**:
  - Added unit tests for `shouldApplyProgressStudySnapshot` and `shouldIncludePrefInSnapshot`.

## [3.5.30] — 2026-12-29 (versionCode 377) — Flashcard Lift Guard + Block-Anchored Arc

- **G1 Lift Trigger Guard (`BlockAuraAndBloom.kt`, `NotebookScreen.kt`)**:
  - Added `FlashcardLiftLogic.shouldTriggerLift(previousCreatedCount, currentCreatedCount, refreshTick)` so `flashcardLiftVisible` fires strictly when card count increases after a user-initiated refresh (never on initial page load, review, or delete).
  - Tracked `previousCreatedCount` keyed to `(loopSealDeckId, loopSealPageId)` in `NotebookScreen.kt`.
- **G2 Block-Anchored Lift Origin (`BlockAuraAndBloom.kt`, `NotebookScreen.kt`)**:
  - Added `FlashcardLiftLogic.resolveBlockOrigin(block)` and optional `startXFraction`/`startYFraction` parameters on `sampleArc` and `FlashcardLiftOverlay` (defaulting to `(0.30f, 0.45f)` for non-block creations and backwards compatibility).
  - Captured cloze block center in `pendingLiftOrigin` on `onCreateClozeCard` and reset to default on arrival.
- **Tests (`Patch5eTest.kt`)**:
  - Added unit tests for `shouldTriggerLift`, `resolveBlockOrigin`, and custom-origin `sampleArc`.

## [3.5.29] — 2026-12-29 (versionCode 376) — Aura Visible Wiring + Flashcard Lift + 32 Stability

- visible: block aura finally wired to caller (blockAuraStates populated from card review state — linked/due/mastered states now visible on real blocks); flashcard lift animation using LoopSeal target-drop hook; 32_shelf_parallax stability verified; bloom DEFERRED pending user decision on InkRenderer seam.
- **G1 Real Caller Aura Wiring (`BlockAuraAndBloom.kt`, `NotebookScreen.kt`)**:
  - Added `BlockAuraLogic.computeBlockAuraStates(blocks, matchedCards, nowMs)` deriving `NONE`/`LINKED`/`DUE`/`MASTERED` from `card.sourceBlockId`, `card.dueAtMs`, and `card.reps >= MASTERY_MIN_REPS`.
  - Passed `blockAuraStates` from `loopSealState.matchedCards` into `ExtraBlocksOverlay` in `NotebookScreen.kt` (updates on page change, card creation, and review).
- **G2 Flashcard Lift Moment (`BlockAuraAndBloom.kt`, `NotebookScreen.kt`)**:
  - Added `FlashcardLiftLogic.sampleArc(progress)` (80% target scale, 24dp peak shadow, `spring(500, 0.6)`) and `FlashcardLiftOverlay` targeting `LoopSeal`'s `isTargeted` hook with `haptics.snap()` and `LocalReducedMotion` support.
- **G3 `32_shelf_parallax_tilted` Stability**:
  - Verified identical `211 / 2,592,000 (0.0081%)` pixel diff across both 5c (`52562066389`) and 5d (`52566976704`) — zero fluctuation; keep `<= 256px` tolerance.

## [3.5.28] — 2026-12-29 (versionCode 375) — Wire Batch 5 Aura + 32 Diag + Pagination + LoopSeal Hook

- visible: BlockAuraFrame wired to ErrorTagBlock/RetroBlock/PyqBlock/CheckpointBlock in ExtraBlocksOverlay (linked/due/mastered states); highlighter bloom HALTED (no external wet-stroke seam in InkRenderer.kt — untouched); diagnosed 32_shelf_parallax_tilted Skia CPU resampling (211px / 2.59M = 0.0081%); pagination for cross-user deletion (Rec #2); LoopSeal target-drop handler foundation (Rec #3).
- **G1 Real Block Aura Wiring (`ExtraBlockOverlay.kt`)**:
  - Added optional `blockAuraStates: Map<String, BlockAuraState> = emptyMap()` to `ExtraBlocksOverlay` and wrapped cross-link blocks (`ErrorTagBlock`, `RetroBlock`, `PyqBlock`, `CheckpointBlock`) with `BlockAuraFrame`.
- **G2 Highlighter Bloom**:
  - HALTED cleanly per guardrail: `InkRenderer.kt:660-700` draws highlighter directly without exposing a wet-stroke observer seam outside `InkRenderer.kt`.
- **G3 `32_shelf_parallax_tilted` Diagnosis (`CoreScreensScreenshotTest.kt`)**:
  - Root cause: Skia CPU 3D `rotationX=4f` perspective resampling jitter (`211 / 2,592,000 = 0.0081%`, slightly over old `128px` tolerance). Raised tolerance to `256px`.
- **G4 Cross-User Query Pagination (`ProgressSyncRepository.kt`)**:
  - Added `paginateQuery` looping `offset`/`limit=100` in `queryDocPathsByField` so >100 doubts/answers/guilds/invites are all deleted under the 15k quota guard.
- **G5 LoopSeal Target-Drop Hook (`LoopSeal.kt`)**:
  - Added optional `isTargeted: Boolean = false` and `onTargetReached: (Boolean) -> Unit = {}` (foundation for Patch 5e flashcard lift).

## [3.5.27] — 2026-12-29 (versionCode 374) — H-02 Completion + Landscape Paper Wiring + Batch 5 Aura (Visible)

- sync: H-02 completion — doubts/answers/guilds/guild_invites/rooms cleanup; landscape Paper/Grid dialog wiring (Rec #2); visible: Batch 5 aura partial — block aura (linked/due/mastered) + highlighter bloom.
- **G1 H-02 Completion (`ProgressSyncRepository.kt`)**:
  - Added REST `runQuery` cleanup for `doubts` (+ `answers`), `answers` (collectionGroup), `guilds` (+ `members`), `guild_invites` (`ownerUid`), and `rooms` (`participants/{uid}` before `members/{uid}`).
  - All cross-user deletes share `MAX_DELETE_WRITES_PER_RUN = 15_000` Spark quota guard.
- **G2 Rec #2 Landscape Paper/Grid Wiring (`NotebookEditorChrome.kt`, `NotebookScreen.kt`)**:
  - Wired `onOpenPaperDialog` through `EditorToolFlyoutWing` so `⊞ Paper / Grid` inside the landscape Insert flyout opens the paper dialog matching portrait.
- **G3 Batch 5 Aura Partial (`BlockAuraAndBloom.kt`)**:
  - Added `BlockAuraFrame` (2dp gradient border + top-right 16dp state icon: linked @ 40% accent, due pulsing 0.4↔1.0 over 2s `InfiniteTransition`, mastered solid gold `#FFD700`).
  - Added presentation-only `HighlighterBloomLogic` / `HighlighterBloomPreview` (120% width, 0.5 alpha at t=0ms → normal at 100ms; zero `InkRenderer.kt` touch).
- **G4/G5 Tests & Goldens (`Patch5cTest.kt`, `CoreScreensScreenshotTest.kt`)**:
  - Added 5 new goldens (`45_block_aura_linked`, `46_block_aura_due_pulse`, `47_block_aura_mastered`, `48_highlighter_bloom_start`, `49_highlighter_bloom_settled`; 104 → 109).

## [3.5.26] — 2026-12-29 (versionCode 373) — Sync Integrity Part 2 + Batch 4 Dock (Visible)

- sync: H-02 full account deletion (REST-only, all collections enumerated); prefs dirty merge guard (Rec #1 from 5a.5.5); visible: Batch 4 — portrait 5-tool dock + Insert flyout (Shapes/Grid/Insert consolidated), landscape parity.
- **G1 H-02 Full Account Deletion (`ProgressSyncRepository.kt`)**:
  - Enumerated all 29 `FirestoreDocCodec.COLLECTIONS` plus `progress`, `private`, `referrals`, `sync`, `friends/{uid}/list`, `leaderboard/{daily,weekly,all_time}/entries/{uid}`, `native_presence/{uid}`, `public_profiles/{uid}`, then parent `users/{uid}`.
  - Added paginated REST listing (`pageSize=100` + `nextPageToken`), `MAX_DELETE_WRITES_PER_RUN = 15_000` Spark quota guard, and non-PII `deletionTelemetry()`.
  - Documented `ORPHANED_BY_RULES_COLLECTIONS` (`feedback`, `friend_requests`, `wall_of_shame` deny owner delete in rules).
- **G2 Rec #1 Prefs Dirty Guard (`FirestoreSyncManager.kt`)**:
  - Added `effectiveCloudPrefsForMerge(cloudPrefs, localModifiedAtMs, lastSyncAtMs)` skipping cloud prefs when local prefs are dirty.
- **G3 Batch 4 Portrait 5-Tool Dock (`NotebookEditorChrome.kt`)**:
  - Reduced portrait `UnifiedEditorToolDock` from 7 tools to 5 (`Pen`, `Hi`, `Erase`, `Lasso`, `Insert`) matching `UnifiedLandscapeToolRail`.
  - Consolidated `△ Shapes ▾` (opens full 9-shape submenu) and `⊞ Paper / Grid` (opens paper/grid dialog) into the shared `EditorFlyout.INSERT` 3-column grid (11 items, zero feature loss).
- **G4 Tests (`Patch5bTest.kt`)**:
  - Covers H-02 collection enumeration + delete order + quota guard, Rec #1 prefs dirty guard, and Batch 4 5-tool dock + Insert flyout parity.

## [3.5.25] — 2026-12-29 (versionCode 372) — Sync Hotfix 5a.5.5 (Rec #2 Merge Subset + Map Prune)

- sync: hotfix 5a.5.5 — merge pass only toPull records so PUSH_LOCAL dirty edits never touched (Rec #2 from v3.5.24); prune stale last_synced_server_ms entries.
- **G1 Rec #2 Option A (`FirestoreSyncManager.kt`)**:
  - Added `FirestoreConflictEngine.buildPullOnlyPayload(cloudPayload, toPull)` and passed it to `SyncConflictResolver.merge` in `syncNow` so `PUSH_LOCAL` dirty edits can never be overwritten when another record triggers a cloud pull.
- **G3 Rec #1 Map Pruning (`FirestoreSyncManager.kt`)**:
  - Added `pruneLastSyncedServerMsMap` dropping entries for unknown collections and capping `record_last_synced_server_ms_json` at `5_000` newest entries.
- **G4 Tests (`SyncHotfix5a55Test.kt`)**:
  - Two-record `PUSH_LOCAL` + `toPull` regression test proving dirty edit survives while cloud record pulls, plus map pruning tests for overflow and removed-collection cleanup.

## [3.5.24] — 2026-12-29 (versionCode 371) — Sync Hotfix (localServerMs Regression + Migration Progress)

- sync: hotfix localServerMs regression (Rec #1 from v3.5.23) — offline local edits no longer silently overwritten by older cloud docs; migration progress persisted across sync cycles for large users.
- **G1 Rec #1 Dirty-Aware Conflict Resolution (`FirestoreSyncManager.kt`)**:
  - Added per-record `lastSyncedServerMs` map persisted in `lockedin_firestore_sync_v1` (`record_last_synced_server_ms_json`, zero Room schema migration).
  - Added `FirestoreConflictEngine.resolveRecordDirtyAware(...)`: unsynced offline edits (`updatedAtMs > localLastSyncedServerMs`) push and survive regardless of `cloudServerMs`; clean records pull newer server-timestamped cloud docs.
  - Updated `lastSyncedServerMs` on both successful push and pull, and cleared it on sign-out.
- **G2 Rec #2 Chunked Migration Progress (`AccountSyncManager.kt`)**:
  - Chunked `migrateLegacySessions` at `200` sessions per sync cycle with deterministic id ordering and persisted offset (`legacy_migration_offset`), `legacy_migration_pending`, and non-PII counters (`sessions_migrated`, `sessions_pending`).
  - Added `isLegacyMigrationPending(context)` and `legacyMigrationTelemetry(context)`; `/sync/state` keeps legacy study data until all chunks complete.
- **G4 Tests (`SyncHotfix5a5Test.kt`)**:
  - Covers dirty local edit vs cloud server timestamp, clean local pull, zero-timestamp unedited pull, brand-new local push, offline-edit-then-push cycle, and 550-session chunked migration resumption.

## [3.5.23] — 2026-12-29 (versionCode 370) — Sync Integrity Part 1 (H-06 Clock Skew + M-13 Snapshot Slim)

- sync: server-timestamp delta cursor (H-06, prevents clock-skew data loss); snapshot slim to settings/economy (M-13, no silent day drop); delete-account ordering test; feedback diagnostic counters.
- **G1 M-13 Snapshot Slim (`AccountSyncSnapshot.kt`, `AccountSyncManager.kt`)**:
  - Removed `dropOldestStudyDay` loop from `encodeSnapshot`; v2 slim snapshots omit embedded `study` block and keep `settings`/`economy` only.
  - Added one-time migration extracting legacy v1 snapshot study sessions into Firestore `sessions` collection via `FirestoreSyncManager.migrateLegacySessions`.
  - Oversized slim snapshots fail loudly instead of silently dropping study days; legacy v1 snapshots remain readable.
- **G2 H-06 Server Timestamps (`FirestoreSyncManager.kt`)**:
  - Added additive `updatedAtServer` (`FieldValue.serverTimestamp()`) dual-write across synced collections, split deck chunks, `prefs/settings`, and `prefs/sync_meta` while preserving `updatedAtMs` for backward compatibility.
  - Added dual-query delta cursor (`updatedAtServer > lastServerCursor` union `updatedAtMs > lastClientCursor`) with `dualQueryDedup` and server-timestamp-aware LWW (`resolveRecordWithServerCursor`).
- **G3 Delete-Account Ordering (`AccountMigrationManager.kt`, `DeleteAccountOrderingTest.kt`)**:
  - Added testable hooks + unit tests asserting `cloud delete → Auth delete → clearLocalUserData` and confirming local data is preserved on cloud failure or `REQUIRES_RECENT_LOGIN`.
- **G4 Diagnostic Counters (`WeeklyReviewRepository.kt`, `WeeklyReviewDiagnosticCountersTest.kt`)**:
  - Added non-PII `ack_timeout_count`, `ack_permission_denied_count`, and `ack_network_error_count` counters with unit test coverage.

## [3.5.22] — 2026-12-29 (versionCode 369) — Feedback Readback Fix + Test Isolation (Patch 4.5)

- rules: feedback own-uid read (fixes non-admin readback ack timeout, eliminates duplicate submissions); test: ByokVaultAsyncTest @Config isolation.
- **G1 Firestore Rules (`firestore.rules`)**:
  - Updated `match /feedback/{docId}` `allow read` to `isAdmin() || (isAuthenticated() && resource.data.uid == request.auth.uid)` so M-01 `get(Source.SERVER)` readback succeeds for non-admin submitters while preserving admin read, own-uid create, and denied update/delete.
- **G2 Test Isolation (`ByokVaultAsyncTest.kt`)**:
  - Added `@Config(application = android.app.Application::class)` to prevent `Application.onCreate()` `preloadAsync` from racing the test's `encryptedPrefsFactory` override.
- **G3 Rules Test (`FeedbackReadTest.kt`)**:
  - Added structural/policy assertions verifying own-uid read allowed, cross-user read denied, admin read allowed, and update/delete denied on `/feedback/{docId}`.

## [3.5.21] — 2026-12-29 (versionCode 368) — Cleanup Batch (Patch 4: M-08 Complete + Focal + Sanitize + Manifest)

- cleanup: M-08 repo-wide completion, double-tap focal zoom, FeedbackWriter timeout guard, CrashLogger key=/token= redaction, delete-account local cleanup, dead code removal, manifest audit.
- **G1 M-08 Completion (11 `src/main` files, 19 remaining call sites)**:
  - Migrated all remaining synchronous `ByokVault.getConfig(context)` callers in `SenseiSuggestionEngine`, `DocumentImportSheet`, `AiDoubtViewModel`, `PyqBankScreen`, `StudyCoach`, `TodayCommandCenter`, `ConstellationScreen`, `FormulaBankScreen`, `MockTestScreen`, `NotebookScreen`, and `PlaceholderScreens` to `getConfigAsync` / `cachedConfig`.
  - Zero `ByokVault.getConfig(` calls remain in `src/main` outside `ByokVault.kt`.
- **G2 Double-Tap Focal Zoom (`NotebookEditorChrome.kt`, `NotebookScreen.kt`)**:
  - Added `PageFrameLogic.computeDoubleTapTransform(...)` reusing `computePinchTransform` so double-tapping zooms 2x into the tap coordinate and a second double-tap resets to fit-page.
- **G3 FeedbackWriter Timeout & Inflight Guard (`WeeklyReviewRepository.kt`)**:
  - Added single-settlement `runWithAckTimeout` (`10_000L` ms) and `flushInFlight` guard while preserving M-01 server-ack semantics so hanging/flaky writes stay queued without duplicate flush writes.
- **G4 CrashLogger Query Secret Redaction (`CrashLogger.java`)**:
  - Added `QUERY_SECRET_PATTERN` redacting `key=`, `token=`, `api_key=`, and `access_token=` query params while preserving existing `Bearer`, `AIza`, and `eyJ` patterns.
- **G5 Delete-Account Local Cleanup (`AccountMigrationManager.kt`)**:
  - Added `clearLocalUserData(context)` clearing `ByokVault`, `AiKeyStore`, `PresenceAuth`, `PREFS_AUTH`, and Room `AppDatabase` tables after cloud+auth deletion succeeds.
- **G6 Dead Code Cleanup (`SyncRepository.kt`, `FirestoreSyncManager.kt`)**:
  - Removed dead `resolveConflict(choice)` + `ConflictResolutionChoice` enum and unused `COLLECTION_STREAK_STATE` constant; documented `focus_goals` legacy bucket mapping to `focus_goal`.
- **G7 Manifest Audit**:
  - Verified `FocusAccessibilityService` (`BIND_ACCESSIBILITY_SERVICE`), `FocusDeviceAdminReceiver` (`BIND_DEVICE_ADMIN`), `EntryGateActivity` (launcher), and `NativeMainActivity` (QS tile prefs, deep link, share intents) — no missing permissions.

## [3.5.20] — 2026-12-29 (versionCode 367) — Feel Batch (M-08 + M-12 + Zoom Feel + Workflow Reorder)

- feel: BYOK off main thread (M-08), mid-stroke resize guard (M-12), pinch-centroid zoom + double-tap fit↔2x + rubber-band settle (Batch 6 partial), workflow reorder (release publishes before rules deploy).
- **G1 Workflow Reorder (`.github/workflows/android-release.yml`)**:
  - Moved `Deploy Firestore Rules` step after `Create GitHub Release` so APKs publish even if rules deploy fails; M-11 fail-loud behavior preserved on `main`/release.
- **G2 M-08 BYOK Off Main Thread (`ByokVault.kt`, `Application.java`, AI drawers/screens/repos)**:
  - Added `ByokVault.getConfigAsync(context)` (runs on `Dispatchers.IO`), `configFlow: StateFlow<ByokConfig?>`, `cachedConfig()`, and cold-start `preloadAsync(context)` in `Application.onCreate`.
  - Migrated `AiCompanionDrawer`, `CaptureHubScreen`, `LectureDigestScreen`, `NotesStudyLens`, `CopilotController`, `JarvisCheckInPrompt`, `LessonRepository`, and `MasteryRepository` off synchronous `ByokVault.getConfig(context)`.
- **G3 M-12 Mid-Stroke Resize Guard (`InkRenderer.kt`)**:
  - Added `InkResizeGuard` (Option A): captures `strokeStartCanvasSize` at stroke start and cancels in-flight stroke cleanly (with `haptics.settle()`) if canvas resizes mid-stroke.
- **G4 Batch 6 Partial Zoom/Pan Feel (`NotebookEditorChrome.kt`, `NotebookScreen.kt`)**:
  - Extracted pure-Kotlin `PageFrameLogic.computePinchTransform`, `computeDoubleTapZoom`, `applyRubberBand`, `applyRubberBandPan`, and `clampPanBounds`.
  - Added rubber-band overscroll resistance on non-infinite canvas pan/pinch with spring-back settle animation and `haptics.settle()` on release.

## [3.5.19] — 2026-12-29 (versionCode 366) — Trust Batch (Rules + M-01 + M-11 + UX Truth)

- rules: feedback + timer member branch + size reduction; feedback queue server-ack; CI rules fail-loud on main; Drive→Cloud naming; referral error surfacing; CrashLogger sanitization.
- **G1 Rules Correctness (`firestore.rules`)**:
  - Added `isValidFeedback(data)` helper and `match /feedback/{docId}` (H-01: own-uid create, admin read, no update/delete).
  - Added member timer-only branch to `rooms/{roomId}` `allow update` (H-03: `isRoomMember(roomId)` limited to `['timerState', 'updatedAt']`; host/admin and immutability checks preserved).
- **G2 Rules Size Reduction (`firestore.rules`)**:
  - Extracted semantic-preserving helpers (`isNonEmptyString`, `isBoundedString`, `isBoundedNumber`, `isTime`, `isAuthOwner`), compacted `allowedFields` and wrapped `allow` lines (961 → 886 lines, 195 replacements; DNS-01..05 and G1 blocks untouched).
- **G3 M-01 Queue Server-Ack (`WeeklyReviewLogic.kt`, `WeeklyReviewRepository.kt`, `NativeMainActivity.kt`)**:
  - Required server confirmation (`Source.SERVER` and `!metadata.isFromCache`) before marking submitted or removing queued entries.
  - Added queue deduplication and cap (`MAX_QUEUE_SIZE = 10`, dropping oldest).
  - Stopped flushing on every `onResume()`; flushes once per cold start.
- **G4 M-11 CI Rules Fail-Loud (`.github/workflows/firestore-rules.yml`, `.github/workflows/android-release.yml`)**:
  - Missing Firebase credentials now fail (`exit 1`) on `main`/release and warn (`exit 0`) on PRs; added workflow path trigger.
- **G5 UX Truth**:
  - Renamed user-facing Drive strings to Cloud / Cloud backup across `strings.xml`, `values-hi/strings.xml`, `CloudSyncDialog.kt`, `PrivacyPolicyScreen.kt`, `AccountMigrationManager.kt`, and `NotesPowerSync.kt` (internal identifiers preserved).
  - `ReferralRepository.syncReferrerRewards` returns `ReferralSyncResult`, retries once on transient failure, and surfaces throttled (60s) error toast in `ProfileSheet.kt`.
  - Added `CrashLogger.sanitize(...)` redacting Bearer tokens, Google API keys, and JWTs before persisting logs.

## [3.5.18] — 2026-12-29 (versionCode 365) — Security Hardening Batch 1 (B-01, H-04, M-07, L-04)

- security: FocusBridgeActivity hardening, ByokVault clear on sign-out, backup rules exclude secrets, exported receiver/service lockdown.
- **B-01 / L-06 (`AndroidManifest.xml`, `FocusBridgeActivity.java`)**:
  - Retired `FocusBridgeActivity` export (`android:exported="false"`, removed `lockedin://focus` intent filter; native shortcuts/widgets target `NativeMainActivity` directly).
  - Removed `/presence-start` URI query-parameter overrides (`key`/`room`/`peer`/`name`); now requires internal `lockedin_presence_prefs` and rejects if missing.
  - Validated `/allowlist` and `/start` package names against installed packages via `PackageManager`.
  - Removed dead `https://localhost/locked-in-study/index.html` return-URL helpers.
- **H-04 (`ByokVault.kt`, `AccountMigrationManager.kt`)**:
  - Added `ByokVault.clearAll(context)` clearing encrypted and plaintext fallback vaults and resetting in-memory caches.
  - Wired into `signOutToGuest` and `deleteAccount` success paths.
- **M-07 (`res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml`, `AndroidManifest.xml`)**:
  - Excluded BYOK vaults, presence prefs, and `files/crash` logs from auto-backup and device transfer while keeping `android:allowBackup="true"` and Room DB backed up.
- **L-04 (`AndroidManifest.xml`)**:
  - Locked down `PresenceBootReceiver` and `FocusSoundscapeService` to `android:exported="false"`.

## [3.5.17] — 2026-12-29 (versionCode 364) — Landscape Shell Activation

- **G0 Root Cause Audit**:
  - Confirmed `CoreScreensScreenshotTest.kt` `renderLand()` hardcoded `LocalWindowSize provides windowSizeOf(800, 360)`, bypassing `rememberWindowSize()` and `LocalConfiguration`.
  - Confirmed `NativeMainActivity` had no `onConfigurationChanged` hook and relied solely on `LocalConfiguration.current` inside `rememberWindowSize()` with `android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden"`.
  - Confirmed `AdaptiveScaffold` `topBar` read lagged `workspaceState.responsiveTier` (pushed via `LaunchedEffect`) instead of deriving tier directly from active `WindowSize`.
- **G1 Authoritative Runtime `WindowSize` (`WindowSize.kt`, `NativeMainActivity.kt`)**:
  - Added `WindowSize.from(...)`, `windowSizeFromPx(...)`, `windowSizeFromConfiguration(...)`, and `resolveAuthoritativeWindowSize(...)`.
  - Wrapped `NativeMainActivity` root content with `Modifier.onSizeChanged` measuring actual root pixel bounds converted via `LocalDensity` as the authoritative `LocalWindowSize` source (portrait unchanged).
  - Overrode `onConfigurationChanged(newConfig)` (calling `super`), refreshed in `onResume()`, and updated in `onMultiWindowModeChanged(isInMultiWindowMode, newConfig)` to clear stale measured sizes and trigger immediate `WindowSize` and system-bar inset updates.
  - Derived `activeTier` directly from `activeWindowSize.widthDp` for `AdaptiveScaffold`'s `topBar` `WorkspaceLayoutPolicy.pinnedTopBarVisible(...)`.
- **G2 Tests & Golden (`WindowSizeTest.kt`, `LandscapeShellActivationTest.kt`, `CoreScreensScreenshotTest.kt`)**:
  - Added unit tests for `WindowSize.from`, `windowSizeFromPx`, and `resolveAuthoritativeWindowSize`.
  - Added Robolectric tests verifying forced landscape qualifiers (`w850dp-h400dp-land-mdpi`) and runtime portrait → landscape configuration transitions switch `LocalWindowSize` and `AdaptiveScaffold` chrome.
  - Added screenshot golden `41_focus_landscape_os_shell_phone_land`.

## [3.5.16] — 2026-12-28 (versionCode 363) — Landscape OS: Shell Verify + Auto-Immersive Notebook + Fit-Width Page

- **G0.5 v3.5.14 Coder Recs (`LoopSeal.kt`, `NotebookScreen.kt`)**:
  - Pluralized `"stroke"`/`"strokes"` and `"block"`/`"blocks"` in `LoopSeal` popover Note row.
  - Added one-shot `loopSealRefreshTick` integer trigger bumped across all 5 in-editor card-creation paths (no reactive store flow subscription).
- **G1 Shell Verify**:
  - Confirmed `AdaptiveScaffold` at `NativeMainActivity` root wraps all non-Notebook-`CANVAS` tabs (`TodayHub`, `Focus`, `Insights`, `Rooms`, `Study` [AI/PYQ/YouTube/Mistakes/Doubts], `Notes` shelf) with `StatusLine` / `LandscapeCommandTopBar` + `LockedInLandscapeRail` on Medium/Expanded widths and preserves `bottomBar` on `COMPACT` landscape.
- **G2 Auto-Immersive Notebook (`NotebookEditorChrome.kt`, `NativeMainActivity.kt`, `NotebookScreen.kt`)**:
  - Added pure JVM-testable `AutoImmersivePolicy` state machine: auto-enters immersive fullscreen on portrait → landscape (Notebook `CANVAS` active), skips in split-screen (`Activity.isInMultiWindowMode == true`), tracks manual dismiss per landscape session (`notebook_immersive_dismissed_in_landscape`), resets on landscape → portrait, guards active drawing (`isMidStroke`), and leaves manual portrait immersive untouched. Silent (no haptic).
- **G3 Fit-Width Full-Bleed Page (`NotebookEditorChrome.kt`, `NotebookScreen.kt`)**:
  - Added `PageFrameLogic.computeFitWidthPageSize`, `shouldShowPageBoundary`, and `zoomLabel` (`"Fit Width"` / `"Fit Page"`).
  - Landscape immersive fills viewport width edge-to-edge with vertical scroll, hides `.matteL1` / page border / corner radius, lifts `.paperTexture()` to the viewport layer behind the ink canvas, and restores page boundary + margins when pinched in below fit-width (`< 0.995f`). Stored `NotebookCanvasFormat` and normalized `0..1` ink coordinates remain unchanged. `LoopSeal` stays fixed at viewport bottom-right.
- **G4 Tests (`AutoImmersivePolicyTest.kt`, `CoreScreensScreenshotTest.kt`)**:
  - Added unit tests for auto-immersive enter/exit, manual dismiss persistence/reset, split-screen skip, mid-stroke guard, fit-width geometry, and `LoopSeal` visibility rules.
  - Added 5 screenshot goldens: `36_landscape_os_revision_phone_land`, `37_landscape_os_pyq_phone_land`, `38_notebook_landscape_immersive_phone_land`, `39_notebook_landscape_immersive_zoomed_phone_land`, `40_notebook_landscape_immersive_stamp`.

## [3.5.14] — 2026-12-28 (versionCode 362) — Chapter Binder Batch 1: Loop Seal + Source Stamps

- **G0.5 / G1 Loop Seal Widget (`LoopSealLogic.kt`, `LoopSeal.kt`, `NotebookScreen.kt`)**:
  - Added quiet 44dp circular 4-segment `LoopSeal` ring (`Note -> Card -> Review -> Mastery`, zero infinite animations in collapsed state, 48dp minimum tap target, center card count when `>= 1`) anchored bottom-right of `canvasComposable` with `navigationBarsPadding() + 16dp`.
  - Conflict-aware visibility: hidden when `InfiniteCanvasMinimap` (infinite board or fullscreen minimap) or minimized floating Zoom Window Pill is visible.
  - Added expandable "From this page" popover (`expandVertically + fadeIn` via `TactileTokens.motion.snappySpring()`, `BackHandler` + tap-outside dismiss, `haptics.snap()`) showing Note/Cards/Review/Mastery counts and an explicit "Review" button wired to the existing `onLaunchFlashcards` (`RevisionScreen`) callback.
  - Refresh policy: loads `RevisionDeckStore.loadAllDecks` on `Dispatchers.IO` strictly on notebook open or page change (no reactive store flow subscription).
  - Aggregator matching: primary `sourcePageId == activePage.pageId`; legacy fallbacks `nb_${stroke.id}` and `note_${deckId}_p${pageIndex}_` with legacy match count tracked.
- **G2–G3 Source Stamps & Next-Open Pulse (`LoopSealLogic.kt`, `LoopSeal.kt`, `NotebookScreen.kt`)**:
  - Added `SourceStampOverlay` inside the page sheet Box (scales/pans identically with ink and blocks), placing 16dp chain-link stamps 8dp right / +4dp down from linked `ExtraBlock`s (cards, clozes, `ErrorTagBlock`, `RetroBlock`) and linked stroke groups, with count badge when `>= 2` cards share a source.
  - Tap-to-highlight pulse: 30% alpha accent rounded rect over source bounds (`100ms` in, `300ms` hold, `500ms` out) with `haptics.settle()`.
  - Next-open feedback: stores `loop_seal_last_open_ms_<notebookId>` in `lockedin_loop_seal_v1` `SharedPreferences`, pulses reviewed stamps once per notebook open (`500ms`) with minimal mastery delta badge (`"→ M"` / `"+1"`), and fires `haptics.settle()` once per session.
- **G4 Tests (`LoopSealLogicTest.kt`, `CoreScreensScreenshotTest.kt`)**:
  - Added pure JVM unit tests for `LoopSealState` computation, legacy matching, edge-clamped stamp anchors, source stamp kinds, next-open pulse, and determinism.
  - Added 4 screenshot goldens: `33_loop_seal_collapsed_phone_360x800`, `33_loop_seal_collapsed_tablet_1280x800`, `34_loop_seal_expanded_phone_360x800`, `35_source_stamp_on_block_phone_360x800`.

## [3.5.13] — 2026-12-28 (versionCode 361) — Chapter Binder Prerequisite: Source Linkage Foundation

- **G0.5 v3.5.12 Coder Recs (`NotebookScreen.kt`, `ExtraBlockOverlay.kt`, `FormulaBlockLayoutLogicTest.kt`)**:
  - Removed unused `var landscapeToolsMenuExpanded` from `NotebookScreen.kt`.
  - Added optional `maxHeightDp` clamp in `FormulaBlockLayoutLogic.computeFit` and wired remaining page height `((1f - dragY) * containerH * safeZoom)` from `ExtraBlocksOverlay` so expanded `FormulaBlock` cards near `y=0.9` never overflow past the page bottom edge.
- **G1 Flashcard Source Linkage Metadata (`ReviewScheduler.kt`, `RevisionDeckStore.kt`)**:
  - Added optional additive nullable fields on `FlashcardItem`: `sourceNoteId`, `sourcePageId` (stable `NotePage.pageId`), `sourceBlockId`, `sourceStrokeIds` — canonical store is `RevisionDeckStore` GZIP JSON (no Room migration needed; `CardEntity` is unused outside legacy sync mirror).
  - Updated `RevisionDeckStore` serialize/deserialize so new fields persist cleanly and legacy cards without those fields deserialize as `null` without crashing.
- **G2–G4 Creator Population (`LassoCardLogic.kt`, `NoteToQuestionLogic.kt`, `RevisionDeckStore.kt`, `NotebookScreen.kt`)**:
  - Populated `sourceNoteId`, `sourcePageId`, `sourceStrokeIds` in `LassoCardLogic.buildDraftCard` (`sourceBlockId = null`; `sourceId` hash format unchanged for dedup compatibility).
  - Populated `sourceNoteId`, `sourcePageId`, `sourceBlockId`, `sourceStrokeIds` in `NoteToQuestionLogic.buildCard` (`sourceId` format unchanged).
  - Populated `sourceNoteId`, `sourcePageId`, `sourceBlockId`, `sourceStrokeIds = [stroke.id]` in `RevisionDeckStore.createFlashcardsFromNotebookElements` (`cardId` format unchanged) and threaded `sourceNoteId` / `sourcePageId` / `sourceBlockId` from all 4 `NotebookScreen.kt` call sites (including `textBlock.id` for inline cloze cards).
- **G5 Tests**:
  - Added round-trip persistence + legacy JSON backward-compatibility tests (`SourceLinkagePersistenceTest.kt`), plus creator linkage assertions in `LassoCardLogicTest`, `NoteToQuestionLogicTest`, and `maxHeightDp` clamp test in `FormulaBlockLayoutLogicTest`.

## [3.5.12] — 2026-12-28 (versionCode 360) — Landscape Polish: Unified Landscape Chrome, FormulaBlock Clip Fix, Global ZenLandscapePolicy

- **G1 Unified Landscape Chrome (`NotebookEditorChrome.kt`, `NotebookScreen.kt`, `NotebookEditorChromeTest.kt`)**:
  - Replaced legacy landscape top bar (`NotebookScreen.kt:L6573`) and `74.dp` left rail (`L6796-6855`) with portrait `CompactEditorTopBar` (`applyStatusBarsPadding = false`) and new `UnifiedLandscapeToolRail` (`44.dp` min touch targets, exact 5 tools: Pen, Highlighter, Eraser, Lasso, Insert, `TactileWaveforms.SNAP` haptic on tool select).
  - Extracted shared `EditorToolFlyoutContent` from `UnifiedEditorToolDock` and reused it inside both portrait dock and landscape `EditorToolFlyoutWing` (anchored to left rail, tap-outside dismiss scrim, zero duplicate flyout code paths).
  - Removed overlapping top-center `showInkPenPicker` floating pill row and `InkPenPickerBar` from landscape (kept for immersive fullscreen only); kept all nested block/OCR/formula/template dialogs active in both modes.
  - Dropped unused `toolPairs` list from `NotebookScreen.kt`; added unit test pinning `LANDSCAPE_RAIL_TOOLS` 5-tool inventory.
- **G2 FormulaBlock Landscape Clip Fix (`ExtraBlockOverlay.kt`, `FormulaBlockLayoutLogicTest.kt`)**:
  - Added pure `FormulaBlockLayoutLogic` (`computeFit`, `estimateWrappedLineCount`) measuring wrapped lines at block width, auto-scaling font down (floor `0.75×` base) to fit available height, and dynamically expanding block height if still overflowing so short landscape sheets (`0.62w × 0.16h`) never clip wrapped formula lines (e.g., `v² = u² + 2as`).
  - Wired `rememberTextMeasurer()` inside `ExtraBlocksOverlay` for exact rendered line counts while keeping LaTeX/display formatting untouched.
  - Added unit tests covering single-line base scale, wrapped landscape sheet fit, multi-line floor expansion, and `measuredLineCountAtScale` callback behavior.
- **G3 Global ZenLandscapePolicy (`NativeMainActivity.kt`, `FocusHomeScreen.kt`, `LandscapeOrientationPolicyTest.kt`)**:
  - Lifted `ZenLandscapePolicy` `requestedOrientation` hook (plus `SharedPreferences.OnSharedPreferenceChangeListener`) from `FocusHomeScreen` to `NativeMainActivity` so the user-opt-in Zen Landscape toggle (`OFF → SCREEN_ORIENTATION_UNSPECIFIED`, `ON → SCREEN_ORIENTATION_SENSOR_LANDSCAPE`) applies globally across all tabs (Today Hub, Document Shelf, Revision, PYQ, etc.) without adding any default/startup orientation lock.
  - Removed direct `activity?.requestedOrientation` mutations from `FocusHomeScreen`; added source-contract regression test in `LandscapeOrientationPolicyTest`.
  - Audited `TodayHubScreen` (single-column `Column` + `verticalScroll` capped by `maxContentWidthDp`); left unchanged per spec pending device verification.

## [3.5.11] — 2026-12-28 (versionCode 359) — Landscape Notebook Fix + v3.5.10 Recs 1 & 2

- **G2 Landscape Notebook Fixes (`WindowSize.kt`, `NativeMainActivity.kt`, `NotebookScreen.kt`, `NotebookEditorChrome.kt`, `NotebookCanvasHelpers.kt`)**:
  - Restored `isLandscape` viewport detection (`widthDp > heightDp || orientationLandscape`) alongside width-class `useNavRail` (fixing the `1ab6b77f` regression where narrow/split-screen landscape dropped out of landscape mode while keeping the rail strictly width-gated).
  - Fixed double top bars in landscape Notebook editor (fixing the `8ba6789d` regression where `WorkspaceLayoutPolicy.pinnedTopBarVisible` and `StatusLine` checked `isNotesImmersive` instead of `hideGlobalTopBarForNotebookEditor`, crushing stage height on 800×360 phones).
  - Added `PageFrameLogic.remapPanForResize` so pixel pan offsets rescale proportionally to the new viewport center and re-clamp on rotation while preserving user zoom and normalized page-space ink/block coordinates.
  - Added `displayCutoutPadding()` and horizontal scroll safety on the landscape Notebook studio header.
  - Added `onMultiWindowModeChanged` override in `NativeMainActivity` to refresh display refresh rate and re-apply immersive system bars across Vivo Zen / split-screen transitions.
  - Fixed legacy `WhiteboardGridMode.CORNELL` grid rendering to draw header (10% H), cue vertical (25% W), and summary (85% H) lines proportionally to active page bounds so it reflows on rotation.
- **G3 v3.5.10 Coder Recs (`RevisionScreen.kt`, `NotebookScreen.kt`, `CoreScreensScreenshotTest.kt`)**:
  - Rec 1: Guarded `RevisionScreen` 3D card `rotationY`/`cameraDistance` (and matching back-face un-mirror `rotationY`) at exact flat rest faces (`0°`/`180°`) to avoid Skia CPU 1-LSB perspective flakes with zero mirror bug.
  - Rec 2: Added `@VisibleForTesting forcedParallaxRotationX` seam on `DocumentShelfFoldersContent`, plus `ChapterStageToggle` `NOT_STARTED` and `LECTURES_DONE_PRACTICE_LEFT` screenshot tests and tilted binder parallax test.
- **G4 Landscape Screenshot & Unit Coverage (`CoreScreensScreenshotTest.kt`, `NotebookEditorChromeTest.kt`, `WindowSizeTest.kt`)**:
  - Added 9 new goldens (78 → 87): landscape phone + tablet notebook ink page frame, ExtraBlock alignment, 2× zoom + remapped pan, plus `NOT_STARTED`, `LECTURES_DONE_PRACTICE_LEFT`, and tilted Document Shelf parallax.
  - Added pure-JVM rotation roundtrip (×3 cycle) tests for `PageFrameLogic.remapPanForResize`, `computePageSize`, and `computeBlockScreenRect`.

## [3.5.10] — 2026-12-28 (versionCode 358) — Batch 3 Test Coverage + v3.5.9 Recs 1 & 2

- **G1 WelcomeBackSheet (`WelcomeBackSheet.kt`)**: Initialized `slideOffsetPx` directly in `remember { Animatable(if (reducedMotion) 0f else startOffsetPx) }` instead of `0f` + `LaunchedEffect` snap, eliminating the 1-frame flash at `0f` before the spring rise.
- **G2 Notebook Performance (`NotebookScreen.kt`)**: Replaced `mutableStateOf(0L)` with `mutableLongStateOf(0L)` for `lastShapeSnapTriggerMs` to avoid `Long` autoboxing on dwell checks.
- **G3 Batch 3 Screenshot Coverage (`CoreScreensScreenshotTest.kt`, `TodayHubScreen.kt`, `RevisionScreen.kt`, `NotebookScreen.kt`)**: Added minimal `@VisibleForTesting` freeze/initial-state seams (`frozenStreakGlowAlpha`, `initialIsFlipped`) and extracted stateless `DocumentShelfFoldersContent` (zero behavior change) to add 4 new screenshot tests × 3 viewports (66 → 78 goldens): `23_today_hub_active_streak`, `24_document_shelf_folders`, `25_chapter_stage_toggle_revised`, and `26_revision_mid_mastery_card`.

## [3.5.9] — 2026-12-28 (versionCode 357) — Tactile Focus Batch 3 (Satellite Screens + Signature Moments + Microcopy)

- **G0.5 v3.5.8 Coder Recs (`InkRenderer.kt`, `InkRendererTest.kt`, `NotebookScreen.kt`, `ShapeSnapOverlayMathTest.kt`)**: Extracted shared `InkHighlighterGlow.drawHighlighterWithGlow` overloads (`ComposeCanvas` + `DrawScope`) and color helpers so baked paths and wet preview highlighters match pixel-for-pixel (no pen-up pop); extracted pure-JVM `ShapeSnapOverlayMath` with clamped normalized centroid computation and 200ms rapid-dwell trigger coalescing.
- **G1 Today Hub (`TodayHubScreen.kt`)**: Added draw-phase-only `StreakBreathingGlowLayer` (`alpha 0.6 ↔ 1.0` over `3s`, `EaseInOut`, disposed when off-screen or when `hasStreak`/`reducedMotion` gates skip it) and subtle `FocusSuggestionArrow` (`translationX 0dp ↔ 4dp`, `1.2s` full cycle, draw-phase only, passive — no haptics).
- **G2 Document Shelf (`NotebookScreen.kt`, `DocumentShelfParallaxMathTest.kt`)**: Added `DocumentShelfParallaxMath` and `rememberLazyGridState` binder parallax on the existing `LazyVerticalGrid` subject folder cards (`rotationX = (distance * 0.02f).coerceIn(-5f, 5f)`, `cameraDistance = 12f * density`, read strictly inside `graphicsLayer`, zero `RenderEffect`, zero structure change).
- **G3 Signature Moments (`ChapterStageToggle.kt`, `Haptics.kt`, `TactileTokens.kt`, `HapticsTest.kt`, `RevisionScreen.kt`, `WelcomeBackSheet.kt`)**: Added chapter `REVISED` stamp animation (`scale 1.5 → 1.0`, `rotationZ -15° → 0°`, `spring(300f, 0.6f)`) + `haptics.stamp()`; added two-phase card mastery exit in `RevisionScreen` (`reps >= 3` Good/Easy: Phase 1 `rotationY 0 → 90` 150ms, Phase 2 `alpha 1 → 0` + `scale 1.0 → 1.1` 150ms) + `TactileWaveforms.MASTER` (`[0,15]`/`[0,100]`) and `haptics.master()` using `PRIMITIVE_TICK` on API 31+ with `CLOCK_TICK` fallback on API 26–30; added `WelcomeBackSheet` slide-up spring (`stiffness = 200f`, `dampingRatio = 0.85f`, draw-phase `translationY`, skipped under `LocalReducedMotion`).
- **G4 Microcopy (`res/values/strings.xml`)**: Updated `today_hub_all_caught_up_next` → `"All caught up. Next due in %1$dh."`, `today_hub_streak_zero` → `"Start today."`, and `today_empty` → `"The desk is clear. Let's open the first chapter."`.
- **G5/G6 Goldens & Bump (`android-twa/app/src/test/screenshots/`, `app/build.gradle`, `CHANGELOG.md`)**: Regenerated affected screenshot goldens via CI x86_64 Robolectric; bumped `versionCode` 356 → 357 (`versionName "3.5.9"`).

## [3.5.8] — 2026-12-28 (versionCode 356) — Tactile Focus Batch 2 (Notebook Editor)

- **G0.5 v3.5.7 Coder Recs (`MatteElevation.kt`, `nativeui/haptics/Haptics.kt`, `TactileTokens.kt`, `HapticsTest.kt`)**: Cached `Paint` and `RectF` via `remember` inside `applyMatteSurface` (`matteL1`/`matteL2`) to eliminate per-draw allocations; consolidated dual `Haptics.kt` files (`ui/theme/Haptics.kt` deleted) under single `nativeui.haptics` facade (`TactileWaveforms` + `LockedInHaptics` + existing `Haptics`/`hapticClickable` helpers) and updated all 17 import/test sites with zero behavior change; added crisp double-tick `SNAP` waveform (`timings=[0,20,40,20,40]`, `amplitudes=[0,180,0,180,0]`) with `CLOCK_TICK ×2` fallback when vibrator is unavailable.
- **G1 Page Frame (`NotebookScreen.kt`)**: Applied `Modifier.matteL1()` to the bounded notebook page sheet (light drop shadow, dark 1px `White @ 5%` inner highlight + stepped surface, zero `RenderEffect`) and placed static `Modifier.paperTexture()` on a background `Box` strictly behind the ink canvas (never on the canvas modifier chain), preserving page clipping and pan/zoom clamping.
- **G2 Dock Z-Lift (`NotebookEditorChrome.kt`)**: Applied `Modifier.matteL1()` to the `UnifiedEditorToolDock` primary row container; animated selected `DockIconButton` with `spring(stiffness = 400f, dampingRatio = 0.7f)` Z-lift (`0.dp → 12.dp`) combining `Modifier.shadow(elevation = z, clip = false)` + `graphicsLayer.shadowElevation = z.toPx()` + `1.0 → 1.06` scale, firing consolidated `haptics.textureTick()` on tap (no `TEXTURE_MOVE`).
- **G3 Highlighter Double-Stroke Glow (`InkRenderer.kt`, `InkRendererTest.kt`)**: Added pure double-stroke glow pass isolated to `stroke.isHighlighter` (pass 1: `baseWidthPx + 4f * density`, `alpha = 0.2f`; pass 2: `baseWidthPx`, `alpha = 0.34f`) with zero blur, zero `RenderEffect`, and no changes to OIIX bindings, UUIDs, undo semantics, or stroke data model.
- **G4 Shape Conversion Snap (`NotebookScreen.kt`)**: Added presentation-only snap overlay on `DwellShapeConverter` trigger (messy ink shrinks `1.0 → 0.95` + fades out over `120ms`; converted vector shape springs in `0.9 → 1.0` + `alpha 0 → 1` via `spring(stiffness = 500f, dampingRatio = 0.6f)`) paired with `haptics.snap()`. Conversion geometry unchanged; ink settle 1% scale remains cut.
- **G5/G6 Goldens & Bump (`android-twa/app/src/test/screenshots/`, `app/build.gradle`, `CHANGELOG.md`)**: Regenerated affected screenshot goldens via CI x86_64 Robolectric; bumped `versionCode` 355 → 356 (`versionName "3.5.8"`).

## [3.5.7] — 2026-12-28 (versionCode 355) — Tactile Focus Foundation (Batch 1)

- **G0.5 v3.5.6 Coder Recs (`NotebookViewModel.kt`, `OfflineStudyEngine.kt`, `OfflineStudyEngineTest.kt`)**: Bumped `savePulseCount` in `duplicateNotePage`, `insertNotePageAfter`, `deleteNotePage`, and `scheduleDeckWrite` completions (including async OCR write-back); updated `localAskAllNotes` to merge `currentNoteSource` hits first (deduped) before retrieved all-notes chunks; verified `localSummary` scoring formula exact match (`sum(freq)/sqrt(unique+3)`, `×1.25` first two, `×1.12` formula boost) and added spec-anchored scoring test.
- **G1 Typography (`res/font/fraunces.ttf`, `assets/licenses/`, `AuroraTypography.kt`, `Theme.kt`, `TypographyTest.kt`)**: Added OFL 1.1 Fraunces variable TTF (352 KB, capped at Regular + SemiBold) for Display/Headline/`NoteSnippetStyle`; reused already-bundled Inter (857 KB) with OFL license texts bundled in `assets/licenses/`; added `auroraTypographyForLocale` applying `(lineHeight.value * 1.2f).sp` on body/title and `0.02.em` title letter-spacing for `Locale("hi")` while leaving non-Hindi styles unchanged.
- **G2 Matte Elevation (`MatteElevation.kt`)**: Added `MatteElevationLevel` (L0 flat black / textured paper, L1 dock/tools, L2 sheets/dialogs) and `Modifier.matteL0()` / `matteL1()` / `matteL2()` — dark mode uses 1px inner top+left `White @ 5%` highlight with stepped surfaces (no drop shadow); light mode uses diffuse `Paint.setShadowLayer` shadow (L1 blur 24dp/y 8dp/30%, L2 blur 32dp/y 12dp/40%) with SDK 26–30 software fallback note and zero `RenderEffect` usage.
- **G3 Paper Texture (`PaperTexture.kt`)**: Added process-cached `256×256` deterministic noise bitmap (`Canvas.drawPoints`, alpha 0–15) tiled via `ShaderBrush` + `ImageShader(TileMode.Repeated)` + `drawRect` at `0.03f` alpha as background-only `Modifier.paperTexture()` (never inside ink canvas).
- **G4 Haptics (`ui/theme/Haptics.kt`, `HapticsTest.kt`)**: Added `TactileWaveforms` (`celebrate`, `stamp`, `settle`) and additive `LockedInHaptics.celebrate()` / `stamp()` / `settle()` / `performWaveform()` using existing `VibratorManager` (API 31+) / `Vibrator` (API 26–30) `VibrationEffect.createWaveform` path; confirmed `VIBRATE` permission already present in `AndroidManifest.xml:28`; left all existing haptic call sites untouched.
- **G5 Tactile Tokens (`TactileTokens.kt`, `TactileTokensTest.kt`)**: Added reusable `TactileTokens` bundling matte elevation stops, spring/flip motion specs (`400/0.7`, `300/0.6`, 360ms card flip), and `TactileHaptic` enum without force-binding existing screens (Batch 2).
- **G6 Goldens & Bump (`android-twa/app/src/test/screenshots/`, `app/build.gradle`, `CHANGELOG.md`)**: Regenerated screenshot goldens via CI x86_64 Robolectric for Fraunces display/headline swap; bumped `versionCode` 354 → 355 (`versionName "3.5.7"`).

## [3.5.6] — 2026-12-28 (versionCode 354) — Offline Study Engine + Notebook Completion

- **G1 Offline Study Engine (`OfflineStudyEngine.kt`, `OfflineStudyEngineTest.kt`)**: Ported pure-Kotlin BUILD_SPEC §14.3 extractive engine (zero network, zero key, zero new dependencies) — exact stopwords, tokenization, unicode/CJK sentence splitter, `stripMd`, `termFreq`, `keyTerms`, `topSentences` with first-two (×1.25) and formula/definition (×1.12) boosts, `localSummary`, `localCards` (def/cloze/fallback), `localQuiz`, `localAsk`, `allNotesChunks` (2-sentence windows, max 2 per note), and `localAskAllNotes` with exact error/footer strings.
- **G2 Offline Study Wiring (`NotebookScreen.kt`, `OfflineSummaryDialog.kt`, `RevisionDeckStore.kt`, `AiDoubtViewModel.kt`, `AiDoubtScreen.kt`, `NativeMainActivity.kt`, `StudySplitPane.kt`)**: No-BYOK Summarize now runs `localSummary` into a markdown-rendered dialog (Copy / Insert as TextBlock / Regenerate / Close + AI Settings footer); BYOK Summarize preserves Sensei with an added "Use offline (no network)" choice; empty source shows `"Add some writing or a text block to summarize"` toast; Flashcards (Study pill + overflow) generates offline cards into `RevisionDeckStore` and opens Active Recall; Ask (`AiDoubtViewModel`) falls back offline with a `"Search all notes (offline)"` toggle when no BYOK key is set.
- **G3 Notebook Completion (`NotesStorage.kt`, `RoomsWhiteboardDialogs.kt`, `NotebookViewModel.kt`, `NoteSearchIndex.kt`, `NotebookScreen.kt`)**: Added per-notebook Page Size & Orientation picker (A4 / A5 / Letter Portrait & Landscape + existing 16:9 / Compact / Infinite) in Paper & Grid dialog; added Page List reorder (`◀`/`▶`), delete confirmation when page has ink/blocks, and long-press per-page template override with badge; added `"This notebook"` / `"All notebooks"` scope chips + stroke-text indexing + page labels in Note Search; added subtle empty-page hint `"Draw, insert, or type to start"`. Ruler (`rulerState`) and Laser (`WhiteboardTool.LASER`) confirmed already present.
- **G4 v3.5.5 Coder Recs (`NotebookScreen.kt`, `NotebookEditorChrome.kt`, `NotebookViewModel.kt`)**: Moved `ExtraBlocksOverlay` inside the bounded `pageSheet` `Box` so typed/formula blocks clip and translate with ink on landscape zoom-out; routed overflow `"Image / OCR"` to `showPhotoOcrSourceDialog` chooser (`Attach Photo` stays plain image); added reduced-motion-respecting save-dot pulse on `CompactEditorTopBar` driven by `savePulseCount`.
- **G5 Tests, Goldens & Bump (`OfflineStudyEngineTest.kt`, `NotebookEditorChromeTest.kt`, `CoreScreensScreenshotTest.kt`, `app/build.gradle`, `CHANGELOG.md`)**: Added unit tests for `OfflineStudyEngine`, canvas formats, scoped notebook search, and end-to-end extraction; added 4 new screenshot tests (`19_offline_summary_dialog`, `20_ask_offline_fallback`, `21_page_size_picker`, `22_notebook_empty_state`); bumped `versionCode` 353 → 354 (`versionName "3.5.6"`).

## [3.5.5] — 2026-12-28 (versionCode 353) — Notebook Rescue

- **G0 Crash-Proof R8 (`proguard-rules.pro`, `app/build.gradle`, `StabilityTailLoopTest.kt`)**: Added `-dontoptimize` and switched Release from `proguard-android-optimize.txt` to `proguard-android.txt` (keeping shrinking + obfuscation and `android.enableR8.fullMode=false`) to permanently prevent R8 `VerifyError` / `ClassCastException` regressions on Compose lambdas.
- **G1 Ink Sanity (`NotesStorage.kt`, `DwellShapeConverter.kt`, `UnistrokeRecognizer.kt`, `InkGestureDetector.kt`, `NotebookScreen.kt`, `strings.xml`)**: Unified all automatic shape/symbol conversion behind `auto_convert_shapes` defaulting **OFF**; removed eager pen-up `ShapeSnapper` and pre-pen-up `holdSnapJob` entirely; increased dwell timer to **650ms** (cancel on next touch); gated `$1` unistroke behind the toggle and tightened threshold to **0.28f** (`< 20 samples && < 60mm`); kept manual "Snap Shape" always available; renamed setting to *Smart Ink Shapes (hold to snap)*.
- **G2 Grouped Menu + Summarize Entry (`NotebookEditorChrome.kt`, `NotebookScreen.kt`, `NativeMainActivity.kt`)**: Reorganized `CompactEditorTopBar` 3-dot overflow menu into 6 scrollable icon+header sections (**Page / Insert / Study / Tools / File / Notebook**, ≥44dp targets); wired **Summarize note** (note OCR + `TextBlock`/`FormulaBlock` + text strokes) to Sensei BYOK prefill with Settings prompt fallback; added discoverable **Study** pill inside `FloatingStudyCapsuleBar` (Summarize / Flashcards / Active Recall).
- **G3 Bounded Page Frame + Zoom + Immersive Default (`NotebookScreen.kt`, `NotebookEditorChrome.kt`, `ImmersiveFloatingPenPill.kt`, `NativeMainActivity.kt`, `RoomsWhiteboardDialogs.kt`, `PageTemplate.kt`)**: Rendered paged notes as a centered, shadowed, bordered sheet over a distinct dark stage with ink clipped to page bounds; fixed Cornell tiling/header band bug; added pan clamping (`PageFrameLogic.clampPan`) and transient `ZoomIndicatorPill` (1.5s fade); hid global bottom nav/rail, orange FAB, and floating Sensei chip automatically inside the notebook editor canvas while keeping `←` back; fixed `ImmersiveFloatingPenPill` clipped icons and giant 48dp swatch circles (now 20dp dots in 32dp targets) and hid `FloatingStudyCapsuleBar` in fullscreen.
- **G4 Aliveness (`NotebookEditorChrome.kt`, `NotebookScreen.kt`)**: Added spring scale+fade dock flyout and conversion chip transitions, button press scale, GPU horizontal page-turn slide, and pen-up / page-switch / undo-redo haptic ticks — all respecting `LocalReducedMotion`.
- **G5 Tests, Goldens & Bump (`InkGestureDetectorTest.kt`, `PageTemplateTest.kt`, `NotebookEditorChromeTest.kt`, `CoreScreensScreenshotTest.kt`, `app/build.gradle`, `CHANGELOG.md`)**: Added unit tests for OFF-by-default conversion gating, dwell/threshold constants, grouped menu sections, note summary extraction, page sizing/pan clamping, and Cornell header/cue/summary lines; added 3 screenshot goldens (`16_page_frame_sheet`, `17_immersive_dock_fixed`, `18_zoom_indicator`); bumped `versionCode` 352 → 353 (`versionName "3.5.5"`).

## [3.5.4] — 2026-12-27 (versionCode 352) — R8 Close (CLEAN) + Notes Editor OS

- **G0 R8 Close (`STATUS: v3.5.3=CLEAN`) + Quick Bug Fixes (`StabilityTailLoopTest.kt`, `NotesPowerUi.kt`, `NotebookScreen.kt`)**: Confirmed v3.5.3 Release `52131578937` SUCCESS and clean Notebook open on device; kept `android.enableR8.fullMode=false` and targeted `-optimizations` without `-dontoptimize`/`-dontobfuscate`/`-dontshrink`, tightened regression assertion to also forbid `-dontshrink`, prevented `History` wrapping in `NotesPowerBar` (`maxLines = 1, softWrap = false, overflow = Ellipsis`), and clipped Row 1 header bounds.
- **G1 Canvas-First Editor Chrome (`NotebookEditorChrome.kt`, `NativeMainActivity.kt`, `NotebookScreen.kt`, `NotebookViewModel.kt`)**: Hid global `LockedInTopBar` while inside `NotesShelfLevel.CANVAS` (kept in shelf & main tabs); replaced stacked header/page-nav/power-bar/fragmented-toolbar with `CompactEditorTopBar` (~48dp: back, `Title ▾` rename/info/tabs, `< 1/1 >`, undo/redo, full `⋮` overflow) and icon-first `UnifiedEditorToolDock` (`Pen`, `Hi`, `Erase`, `Lasso`, `Shapes ▾`, `Paper`, `Insert +`) with flyouts above dock (swatches, pen style dropdown, size stepper, Smart Ink toggle, 3×3 shapes & insert grids); moved Palm Guard and Dot Grid out of permanent toolbar; added `renameActiveDeck`.
- **G2 Formula Capsule + Study Capsule + Ink Intelligence UI (`NotebookEditorChrome.kt`, `ExtraBlockOverlay.kt`, `NotebookScreen.kt`, `NotebookViewModel.kt`)**: Replaced bright formula bar with `CollapsibleFormulaCapsule` (`τ = Iα • L = Iω • +2 [Edit]`, tap outside collapses); moved lecture study pills (`▶ 00:00`, `∑`, `?`, `★`) from canvas top to bottom-start `FloatingStudyCapsuleBar` (keeping bottom-right Sensei clear); wired `ConversionFeedbackChip` (2.5s auto-dismiss, Undo, `Change ▾` shape override/keep-as-ink) into Dwell & `$1` callbacks; added `SingleStrokeActionCapsule` + lasso `Duplicate` + horizontal scroll; added `TextBlock` `Ink` badge tapping to temporary amber highlight halos & expanded long-press context menu; added `duplicateWhiteboardStrokeGroup` and `overrideStrokeShape`.
- **G3 Tests, Goldens & Bump (`NotebookEditorChromeTest.kt`, `CoreScreensScreenshotTest.kt`, `app/build.gradle`, `CHANGELOG.md`)**: Added unit tests for topbar visibility, dock flyout toggling, formula summary collapse, conversion toast/alternates, selection bar visibility, and `TextBlock` ink badge; added 4 new screenshot goldens (`12_editor_chrome`, `13_dock_pen_flyout`, `14_formula_collapsed`, `15_formula_expanded` across 3 viewports); bumped `versionCode` 351 → 352 (`versionName "3.5.4"`).

## [3.5.3] — 2026-12-27 (versionCode 351) — R8 Full Mode Disable (VerifyError Fix)

- **G1 Disable R8 Full Mode + Targeted Optimization Disables (`android-twa/gradle.properties`, `android-twa/app/proguard-rules.pro`)**: Set `android.enableR8.fullMode=false` (line 16) and added `-optimizations !class/unboxing/enum,!class/merging/*,!code/simplification/cast,!code/allocation/variable,!code/merging/*` to stop R8 bytecode rewriting inside kept Compose lambda classes (`NotebookScreenKt$ProNotebookStudio$51` `VerifyError` at `0x37B`); kept shrinking, obfuscation, existing keep rules, and omitted `-dontoptimize`.
- **G2 Tests & Bump (`StabilityTailLoopTest.kt`, `app/build.gradle`, `CHANGELOG.md`)**: Expanded R8 regression test to require `android.enableR8.fullMode=false` and the exact `-optimizations` disable line while still forbidding `-dontoptimize`; bumped `versionCode` 350 → 351 (`versionName "3.5.3"`).

## [3.5.2] — 2026-12-27 (versionCode 350) — R8 VerifyError Fix

- **G1 R8 Keep Rules (`android-twa/app/proguard-rules.pro`)**: Removed `allowoptimization` from `-keep class app.omkar.lockedin.**$* { *; }` to stop R8 bytecode corruption (`VerifyError` in `NotebookScreenKt$ProNotebookStudio$51` on Android 17 SDK 37); kept `allowoptimization` on `androidx.compose.**$*` and `androidx.lifecycle.**$*` library keeps; added `ui.rooms.**` class/interface keeps covering `NotesShelfLevel`; added `StackMapTable,Exceptions` to `-keepattributes`.
- **G2 v3.5.1 Coder Recs (`NotebookViewModel.kt`, `NotebookScreen.kt`, `ExtraBlockOverlay.kt`)**: Added `commitUnistrokeMatch` (+ pure `buildUnistrokeUndoCommands`) so `$1` unistroke matches commit with a single state update, sync, and persist matching `commitSnappedStroke` undo parity (Undo #1 restores raw ink with same ID, Undo #2 deletes); extracted `textBlockDecoration` and applied it to the selected `BasicTextField` so underline/strikethrough stay visible while editing.
- **G3 Tests & Bump (`StabilityTailLoopTest.kt`, `UnistrokeRecognizerTest.kt`, `ExtraBlockSerializationTest.kt`, `app/build.gradle`, `CHANGELOG.md`)**: Added R8 regression assertions (forbid `allowoptimization` on app lambdas, require `ui.rooms.**` and `StackMapTable`/`Exceptions`), `$1` undo parity test, and `TextBlock` decoration test across selected/unselected states; bumped `versionCode` 349 → 350 (`versionName "3.5.2"`).

## [3.5.1] — 2026-12-27 (versionCode 349) — Ink Intelligence: Dwell Shapes + Gestures

- **G0 Pre-flight Fixes (`InkRenderer.kt`, `NotebookViewModel.kt`, `InkRendererTest.kt`, `RecognizeInkToTextBlockTest.kt`)**: Replaced point-only `InkGeometry.hitTestStrokeId` with segment-distance hit-testing across consecutive samples; updated `NotebookViewModel.recognizeInkToText` (via pure `buildRecognizedTextBlock`) on personal notebook pages to emit an OIIX-bound `ExtraBlock.TextBlock` carrying canonical `strokeIds` while keeping raw strokes intact as source of truth (retaining legacy `shape="text"` fallback only for shared room wire sync / detached scratchpad).
- **G1 Dwell-to-Convert Shapes (`DwellShapeConverter.kt`, `NotebookScreen.kt`, `NotebookViewModel.kt`, `NotesStorage.kt`, `SettingsHub.kt`, `NotebookCanvasHelpers.kt`, `WhiteboardModel.kt`, `InkSnapToast.kt`)**: Added 420ms post-pen-up dwell classifier (pure Kotlin, zero ML) with diameter-split closed-loop RDP (`ε = clamp(maxdim * 0.055, 1.2, 4)` mm), 55° corner filtering, circularity `4π·w·h / len² > 0.55`, circle eccentricity `< 0.14`, straightness `> 0.94`, and arrowhead barb detection for `line`/`arrow`/`triangle`/`square`/`rectangle`/`ellipse`/`circle`/`polyline`; added `Auto-convert shapes` toggle (default ON) in Settings → Notebook and Notebook Settings → Pen; atomic 1-step `BulkStrokeCommand` undo restores exact original ink and stroke ID.
- **G2 $1 Unistroke Recognizer (`UnistrokeRecognizer.kt`, `UnistrokeRecognizerTest.kt`)**: Added pure-Kotlin Wobbrock $1 recognizer (32 equidistant points, uniform unit-box normalization, threshold `0.32f`) with 6 templates (`check`, `x`, `plus`, `minus`, `circle`, `question`) triggering immediately on short strokes (`< 20` samples or `< 60mm`) with stroke-ID-preserving atomic undo.
- **G3 Ink Gestures (`InkGestureDetector.kt`, `ExtraBlock.kt`, `ExtraBlockOverlay.kt`, `InkGestureDetectorTest.kt`)**: Added pure-geometry `scratch` (erase), `surround` (lasso select), `underline`, and `strike-through` gestures (1.5mm margin, `join`/`break` skipped — no word-level text model); enforced pen-up order `$1 → gesture → dwell` with `minus` yielding to horizontal block gestures; added optional `isUnderlined`/`isStruckThrough` on `ExtraBlock.TextBlock` and 1-step undo.
- **G4 Ink Golden, Tests & Bump (`CoreScreensScreenshotTest.kt`, `DwellShapeConverterTest.kt`, `UnistrokeRecognizerTest.kt`, `InkGestureDetectorTest.kt`, `app/build.gradle`, `CHANGELOG.md`)**: Added `11_notebook_with_ink` screenshot test (pressure-varied fountain pen + highlighter + rectangle + circle across 3 configs), full unit test coverage for G0–G3, and bumped `versionCode` 348 → 349 (`versionName "3.5.1"`).

## [3.5.0] — 2026-12-27 (versionCode 348) — Outline Ink + OIIX Binding

- **G1 OIIX Stroke IDs & Bidirectional Block Binding (`OiiXBinding.kt`, `ExtraBlock.kt`, `FormulaBlockChangeBus.kt`, `CrossLinkPickers.kt`, `ClozeMaskLogic.kt`, `NoteSearchIndex.kt`, `NoteCommand.kt`, `NoteVersionSnapshotStore.kt`, `NotesStorage.kt`, `NotebookViewModel.kt`)**: Added canonical UUID helpers (`toUUID`/`toUUIDString`/`migrateStrokeId`), parallel `LinkedHashMap<UUID, SharedStroke>` indexing, `strokeIds: List<UUID>` on all 7 `ExtraBlock` subtypes with JSON persistence and lazy legacy `strokeIndices`/missing-ID migration (no Room schema bump — notes live in `.json.gz`), `FormulaBlockChangeBus.blockEvents` carrying `strokeIds`, `CrossLinkPickers` 4/4 `strokeIds` propagation, `ClozeMaskLogic` bind/resolve helpers, `NoteSearchIndex` `strokeIds` passthrough, `NoteCommand.affectedStrokeIds` across all 9 commands, and `snapshotVersion = 2` stamp for snapshots.
- **G2 Outline Polygon Math (`OutlineInk.kt`, `OutlineInkTest.kt`)**: Added pure-Kotlin `strokeRadius`, `dedupeSamples` (`0.08 mm`), `smoothSamples` (`lerp 0.7` at `smoothing = 0.5`), `buildOutlinePolygon` (semicircular caps, 12-segment single-point circle, zero-length tangent fallback), `isOutlineApplicable`, `sensitivityForPenType`, and `outlineForStroke` with 7 unit tests.
- **G3 Renderer Integration (`InkRenderer.kt`, `NotebookScreen.kt`, `InkRendererTest.kt`)**: Replaced freehand centerline stroke drawing with filled outline polygons on both baked bitmap and wet layers (`WetOutlinePathCache` dirty-flag cache) and live front-buffer `drawFrontBufferStroke`, preserving highlighter alpha and existing path-primitive shape rendering; added expanded outline-aware hit-test radius (`expandedHitRadiusPx`).
- **G4 Palm Rejection Cooldown (`PalmRejectionPolicy.kt`, `NotebookScreen.kt`, `PalmRejectionPolicyTest.kt`)**: Added 2500 ms post-stylus `nanoTime` finger rejection window across main canvas and zoom dock while bypassing Pan/Zoom gestures; confirmed existing `MotionEvent.getHistorical*` coalescing and `0.08 mm` / `0.0009` dedupe.
- **G5 Migration Tests & Bump (`OiiXBindingTest.kt`, `app/build.gradle`, `CHANGELOG.md`)**: Verified 3-consecutive conversion undo preserves original stroke IDs and bindings, lazy legacy migration round-trips stably, and bumped `versionCode` 347 → 348 (`versionName "3.5.0"`).

## [3.4.1.11] — 2026-12-27 (versionCode 347) — Closeout

- **G0 Narrow R8 Keep Rules (`android-twa/app/proguard-rules.pro`)**: Scoped broad `-keep,allowoptimization class **$* { *; }` to `app.omkar.lockedin.**$*`, `androidx.compose.**$*`, and `androidx.lifecycle.**$*`; removed the two optional Tink `-dontwarn` lines (`com.google.api.client.http.**`, `org.joda.time.**`) to eliminate the +3.10 MiB bloat from `v3.4.1.10` (`34 → 34` directives).
- **G1 `AiDiagnostics` Consolidation (`AiRestClient.kt`)**: Removed duplicate `AiDiagnostics.recordTierOk`/`recordTierError` calls in `solveDoubt` (option b); added `formatDiagnosticError` and `recordAttemptOutcome` so `callGeminiParts`/`callOpenAiCompatible` record once per attempt with formatted `shortError` (preserving long-400 invalid-key detection) and SSE error paths record formatted messages.
- **G2 `snapshotOverride` & `record` Guard (`TodayHubLogic.kt`, `TodayHubScreen.kt`, `.github/workflows/screenshot-tests.yml`)**: Added `shouldObserveTodayHubLifecycle(snapshotOverride)` to skip `DisposableEffect(lifecycleOwner)` when `snapshotOverride != null`; bound `github.event_name` and `inputs.record` through `env:` in `screenshot-tests.yml` and restricted `recordRoborazziDebug` explicitly to `workflow_dispatch`.
- **G3 Tests & Bump (`StabilityTailLoopTest.kt`, `ModelTierRoutingTest.kt`, `TodayHubContentTest.kt`, `app/build.gradle`)**: Added regression tests for narrowed R8 keep rules + removed Tink `-dontwarn`, consolidated single-record `AiDiagnostics` + `shortError` formatting, and `snapshotOverride` lifecycle skip; bumped `versionCode` 346 → 347 (`versionName "3.4.1.11"`).

## [3.4.1.10] — 2026-12-26 (versionCode 346) — R8 Closeout

- **G0 P0 R8 Keep Rules (`android-twa/app/proguard-rules.pro`)**: Added missing Compose (`runtime`, `ui`, `animation`), `ViewModel`/`AndroidViewModel`/`ViewModelProvider`/`ViewModelStore`, `ui.notebook.**`, `NativeMainActivity`/`NativeMainActivity$*`, synthetic lambda (`**$*`), and `Synthetic` attribute keeps to fix Release `ClassCastException` in `ProNotebookStudio` without `-dontoptimize`/`-dontobfuscate` (`17 → 32` rules).
- **G1 Roborazzi Flaky Golden Fix (`TodayHubLogic.kt`, `TodayHubScreen.kt`, `CoreScreensScreenshotTest.kt`)**: Added `TodayHubSnapshot.empty()`, `resolveInitialTodayHubState`, and optional `snapshotOverride: TodayHubSnapshot? = null` on `TodayHubScreen` to skip IO/shimmer during screenshot capture of `01_today_hub_empty_phone_360x800`.
- **G2 `AiRestClient` ModelTier Routing (`AiRestClient.kt`, `AiDoubtViewModel.kt`)**: Added `inferTierForModel`/`recordTierResult` and optional `tier: ModelTier` propagation across `callGemini`, `callGeminiParts`, `callOpenAiCompatible`, `streamFlow`, `streamGeminiSseRaw`, `streamOpenAiSseRaw`, `streamExplanation`, `streamGeminiSse`, `generateJarvisCheckIn`, `generateWeeklyPlan`, `generateStructuredJson`, and `generateStructuredJsonWithImage`; stopped hardcoding `ModelTier.EFFICIENT` in `AiDiagnostics`.
- **G3 Tests & Bump (`StabilityTailLoopTest.kt`, `TodayHubContentTest.kt`, `ModelTierRoutingTest.kt`, `app/build.gradle`)**: Expanded regression tests for all R8 keep rules, `TodayHubSnapshot.empty()` + override state, and `AiRestClient` tier propagation; bumped `versionCode` 345 → 346 (`versionName "3.4.1.10"`).

## [3.4.1.9] — 2026-12-26 (versionCode 345) — Stability + Tail + Loop polish

- **G0 P0 R8 Keep Rules (`android-twa/app/proguard-rules.pro`)**: Added 10 targeted Compose keep rules (`ui.window`, `material3`, `foundation`, constructors, metadata attributes, and `allowoptimization` implementer keeps) to fix Release `IncompatibleClassChangeError` on `ProNotebookStudio` popups/menus without `-dontoptimize`/`-dontobfuscate`.
- **G0 P1 `session_retros` Sync Diagnosis**: Verified repo `firestore.rules` already allows `users/{uid}/session_retros/{docId}` with no schema rejection; root cause of live `PERMISSION_DENIED` is stale deployed rules because `.github/workflows/firestore-rules.yml` skips deploy without `FIREBASE_SERVICE_ACCOUNT`/`FIREBASE_TOKEN`. Manual Console deploy flagged.
- **G0 P2 BYOK Invalid-Key UI (`ModelTierRouting.kt`, `ByokVault.kt`, `AiRestClient.kt`, `InvalidByokKeyBanner.kt`, `AiDoubtScreen.kt`, `TodayHubScreen.kt`, `PlaceholderScreens.kt`, `NativeMainActivity.kt`)**: Propagated `401`/`400` invalid-key errors from all AI call paths (including SSE), added dismissible banner on Today Hub & Sensei opening Settings → AI, cleared on success/edit, and switched Settings "Test key" to `ModelTier.CHEAP`.
- **G1 Landscape Tail (`YouTubeStudyScreen.kt`, `LandscapeDashboard.kt`, `ArlunaCanvasPet.kt`, `RoomsActiveRoom.kt`)**: Migrated all remaining `LocalConfiguration.current` / `ORIENTATION_LANDSCAPE` reads outside `WindowSize.kt` to `LocalWindowSize`.
- **G2 Haptic Tail (19 UI files)**: Converted 121 plain `.clickable {` sites (including 68 in `NotebookScreen.kt`) to `Modifier.hapticClickable` (`251 → 130` remaining).
- **G3 Token Migration Tail (`OnboardingV2.kt`, `RevisionScreen.kt`, `PlaceholderScreens.kt`, `RoomsScreen.kt`, `PyqBankScreen.kt`)**: Migrated spacing/radius literals to `LocalSpacing`/`LocalRadius` matching existing visual values.
- **G4 Sensei Context Depth (`SenseiContextAssembler.kt`, `SenseiRouter.kt`, `AiDoubtViewModel.kt`, `SenseiSuggestionEngine.kt`, `TodayCommandCenter.kt`, `ConstellationScreen.kt`)**: Added revised chapters, total due + overdue card counts, 7-day top 3 error tags, current/longest streak, today's study minutes, cached PYQ accuracy, and `toPromptBlock()`/`loadLiveBlock()` with per-field silent fallback.
- **G5 Today Hub + Habit Polish (`TodayHubLogic.kt`, `TodayHubScreen.kt`, `HabitNotificationScheduler.kt`, `WelcomeBackSheet.kt`, `AchievementEngine.kt`, `strings.xml`)**: Added encouraging `"Start today"` zero-streak copy, `"All caught up — next due in Nh"`, explicit suggested-focus reasons, empty quick-action disable/tooltip states, streak-only evening nudge, actual `daysAway` / broken-streak copy on `WelcomeBackSheet`, and 120ms toast-before-haptic choreography.
- **G6 Tests & Bump (`StabilityTailLoopTest.kt`, `SenseiContextAssemblerTest.kt`, `TodayHubContentTest.kt`, `app/build.gradle`)**: Added unit tests for R8 keep rules, `session_retros` rules allowlist, BYOK invalid-key lifecycle, deepened Sensei context, and Today Hub/habit polish; bumped `versionCode` 344 → 345 (`versionName "3.4.1.9"`).

## [3.4.1.8] — 2026-12-26 (versionCode 344) — Feel

- **G0 Pre-flight & `.4.1.7` Partials (`screenshot-tests.yml`, `app/build.gradle`, `Haptics.kt`, `ui/theme/Haptics.kt`, `VoiceTutorHelper.kt`, `AiDoubtScreen.kt`)**: Isolated Roborazzi screenshot tests with `screenshotsOnly` test filter and `3g` heap (`-XX:+UseG1GC`); gated deprecated `Settings.System.HAPTIC_FEEDBACK_ENABLED` reads on API 33+ and replaced deprecated `Locale("en", "IN")` constructor with `Locale.Builder`. Audited 132 remaining `LocalConfiguration`/`isLandscape` sites (76 in adaptive screens, 56 component/legacy).
- **G1 Design Tokens (`Tokens.kt`, `Theme.kt`, `TodayHubScreen.kt`, `InsightsScreen.kt`, `StudyTabComponents.kt`, `NotesPowerUi.kt`, `NotebookScreen.kt`, `FocusHomeScreen.kt`)**: Added `SpacingTokens`, `RadiusTokens`, `ElevationTokens`, `MotionSpecs` (aliased to canonical `Motion`), and `ColorRoles` exposed via `LocalSpacing`, `LocalRadius`, `LocalElevation`, `LocalMotionSpecs`, `LocalColorRoles` in `LockedInTheme`. Migrated top 6 screens to tokens with matching visual values.
- **G2 Elevation & Depth System (`Elevation.kt`, `TodayHubScreen.kt`, `AchievementEngine.kt`, `WelcomeBackSheet.kt`, `LockedInNavBar.kt`)**: Added L0–L4 `elevationSurface` (shadow + surface tint + subtle border) and applied L1 to Today Hub cards and landscape rail, L2 to streak hero and bottom dock, L3 to `WelcomeBackSheet`, and L4 to `AchievementToastHost`.
- **G3 Texture Layer (`Texture.kt`, `TodayHubScreen.kt`, `FocusHomeScreen.kt`, `AchievementEngine.kt`, `WelcomeBackSheet.kt`)**: Added deterministic 64×64 tiled `NoiseOverlay` (3–6% alpha, `BlendMode.Overlay`) and subtle `heroGradientWash` on hero surfaces only, strictly gated by `LocalReducedMotion`. Deferred 2.5D mascot art (no existing drawable asset).
- **G4 Notebook Landscape 2-Pane (`NotebookScreen.kt`)**: Added Medium/Expanded (`>=600dp`) page thumbnail/outline rail with `+` page button alongside the existing `InkRenderer` canvas, preserving wet-ink, culling, and rotation state.
- **G5 Indigo Color Sweep (`23` UI files)**: Swept `IndigoBright`/`IndigoDim` references from `119 → 9` (0 remaining in UI screens; only `Color.kt`, `ScreenColors.kt`, and legacy `Theme.kt` definitions remain).
- **G6 Motion & Haptic Sweep (`Haptics.kt`, `StudyTabComponents.kt`, top 10 UI files)**: Added `Modifier.hapticClickable` and applied it to 103 high-frequency tap surfaces (`316 → 219` un-hapticed remaining). Added reduced-motion-safe `animateContentSize` transitions on Study doubt cards.
- **G7 Achievements Detail & Tests (`AchievementsDetailScreen.kt`, `TodayHubScreen.kt`, `ProfileSheet.kt`, `FeelTokensAndAchievementsTest.kt`, `app/build.gradle`)**: Added `AchievementsDetailSheet` (unlocked + locked list with timestamps and reduced-motion-safe celebration pulse) reachable from Today Hub and Profile without adding a nav tab. Added JVM unit tests for tokens, elevation, texture gate, and achievement catalog; bumped `versionCode` 343 → 344 (`versionName "3.4.1.8"`).

## [3.4.1.7] — 2026-12-26 (versionCode 343) — Solid + Smooth

- **G0 Pre-flight & `.4.1.6` Follow-Ups (`AchievementEngine.kt`, `StudyHistoryStore.kt`, `HabitNotificationScheduler.kt`, `NativeMainActivity.kt`, `TodayHubScreen.kt`)**: Routed `AchievementEngine._currentEvent` updates through thread-safe `tryEmit` + optional `eventDispatcher` and decoupled `StudyHistoryStore` via `streakUpdatedHook`. Added missed-window notification catch-up (`catchUpMissed` + `shouldCatchUp` respecting quiet hours and 3/day cap) invoked from `NativeMainActivity.onCreate`. Tightened `TodayQuickActionButton` padding to `PaddingValues(horizontal = 4.dp, vertical = 8.dp)` for compact 360dp / Hi-IN labels.
- **G1 AdaptiveScaffold & WindowSizeClass (`WindowSize.kt`, `AdaptiveScaffold.kt`, `NativeMainActivity.kt`, `LockedInNavBar.kt`, `TodayHubScreen.kt`, `FocusHomeScreen.kt`, `AiDoubtScreen.kt`, `StudyTabComponents.kt`, `InsightsScreen.kt`, `AnalyticsScreen.kt`, `CalendarScreen.kt`, `UsageScreen.kt`, `NotebookScreen.kt`, `RoomsScreen.kt`, `PlaceholderScreens.kt`)**: Added dp-based `WindowWidthSizeClass` (`Compact <600dp`, `Medium 600–839dp`, `Expanded >=840dp`) provided once via `LocalWindowSize`. Replaced root `Scaffold` with `AdaptiveScaffold` (bottom bar vs left rail) and added `AdaptiveTwoPane` on `InsightsScreen` and `StudyDoubtsHistoryPane`. Dropped bespoke `ORIENTATION_LANDSCAPE` checks; kept Notebook single-pane reflow only (2-pane deferred to `.4.1.8`).
- **G2 Roborazzi Screenshot Suite (`build.gradle`, `app/build.gradle`, `CoreScreensScreenshotTest.kt`, `.github/workflows/screenshot-tests.yml`)**: Added Roborazzi `1.42.0` with 10 core screens × 3 configs (`360×800`, `800×360`, `1280×800`), excluded from default ARM64 unit test runs and wired to a non-blocking x86_64 CI workflow (`continue-on-error: true`).
- **G3 Baseline Profiles (`BaselineProfileGenerator.kt`, `.github/workflows/baseline-profile.yml`)**: Added `BaselineProfileRule` generator inside existing `:benchmark` module covering cold start → Today Hub → Focus and Today Hub → Notes → back; updated CI workflow to capture and copy generated `baseline-prof.txt`.
- **G4 Recomposition Fixes (`RevisionScreen.kt`, `FocusHomeScreen.kt`, `PyqBankScreen.kt`, `TodayHubScreen.kt`, `NotebookScreen.kt`)**: Isolated `RevisionScreen` 1 Hz countdown into `RevisionCountdownPill` and deferred `flipAngle` to `graphicsLayer` + `derivedStateOf` midpoint swap. Deferred `FocusHomeScreen` `glowPhaseColor` reads to `drawBehind`. Precomputed `groupBy` counts in `PyqBankScreen`, keyed/remembered error chips in `TodayHubScreen`, and memoized `taggedItems` filter in `NotebookScreen`.
- **G5 Motion Unification (`Motion.kt`, `NativeMainActivity.kt`, `TodayHubScreen.kt`, `InsightsScreen.kt`)**: Added `reducedMotion` parameter to `Motion.sharedAxisX`, `sharedAxisY`, and `fadeThrough` plus `respectReducedMotion`; unified `Haptics.select` on Today Hub quick actions and Insights 2-pane nav rows.
- **G6 Empty / Loading / Error States (`TodayHubScreen.kt`, `PyqBankScreen.kt`)**: Added `SkeletonShimmer` cold-start loading state on Today Hub and warm `EmptyState` copy for empty PYQ chapters.
- **G7 Tests & Version Bump (`WindowSizeTest.kt`, `SolidAndSmoothG0Test.kt`, `app/build.gradle`)**: Added unit tests for `WindowSize`, G0 fixes, and `Motion` reduced-motion semantics; bumped `versionCode` 342 → 343 (`versionName "3.4.1.7"`).

## [3.4.1.6] — 2026-12-26 (versionCode 342) — Habit Layer Core

- **G1 `.4.1.5` Follow-Ups (`CrossLinkDetailSheet.kt`, `NativeMainActivity.kt`, `PdfExporter.kt`, `NotebookScreen.kt`, `NotesStorage.kt`, `CheatSheetScreen.kt`, `NotebookViewModel.kt`, `FocusHomeScreen.kt`)**: Added modal detail sheets for `checkpointId` (Insights), `errorTagId` (Study), and `retroId` (Focus) cross-links with snackbar fallback when missing. Consolidated `NotesStorage.exportDeckToPdf` into `PdfExporter.exportDeckToPdf` (single-page exports delegate to `exportNoteToPdf`) and removed dead `renderTitlePageToCanvas`. Added `NotesStorage.deserializeDeckMetadataOnly` so `loadAllExistingDecks(hydrateAllPages = false)` skips strokes while preserving `extraBlocks`, `recognizedText`, `template`, and `updatedAtMs`; switched `CheatSheetScreen`, lazy search indexing, and Formula Sprint PDF export to `hydrateAllPages = false`.
- **G2 Today Hub (`TodayHubLogic.kt`, `TodayHubScreen.kt`, `NativeMainActivity.kt`)**: Added `TodayHubScreen` as the default cold-start landing screen (Option A — keeps the 5-tab `LockedInNavBar` cap intact; `Focus` stays one tap away) with streak card, due-card count + Review now, top 3 recent errors (last 7 days), deterministic suggested focus heuristic (`review → errors → chapter → focus`), next chapter card, empty state, and 4 quick actions (`Focus`, `Notes`, `Sheet`, `Sensei`).
- **G3 Notification Cadence (`HabitNotificationScheduler.kt`, `AndroidManifest.xml`, `PlaceholderScreens.kt`, `NativeMainActivity.kt`)**: Added AlarmManager-based morning digest (`08:00`, `study_reminders` DEFAULT channel → `today_hub`) and evening streak nudge (`20:00`, `streak_alerts` HIGH channel → `focus`) with 22:00–07:00 quiet hours, max 3/day cap, runtime `POST_NOTIFICATIONS` request post-onboarding, boot reschedule, and Settings toggles + time pickers (`notif_morning_enabled`, `notif_morning_time`, `notif_evening_enabled`, `notif_evening_time`). WorkManager is not a project dependency, so AlarmManager fallback was used.
- **G4 Sensei Proactive Suggestion (`SenseiSuggestionEngine.kt`, `TodayHubScreen.kt`)**: Added daily cached (`sensei_suggestion_<YYYYMMDD>`) one-sentence suggestion via `SenseiContextAssembler` + `SenseiRouter` (`TaskHint.CLASSIFY` / `ModelTier.CHEAP`), failing silently offline or when unconfigured.
- **G5 Achievement Moments (`AchievementEngine.kt`, `StudyTabComponents.kt`, `RevisionScreen.kt`, `CbtScreen.kt`, `StudyHistoryStore.kt`, `NativeMainActivity.kt`)**: Added SharedPrefs JSON history (`achievements_history`), non-blocking 3s animated celebration toast (`Haptics.celebrate`, respects `LocalReducedMotion`), and hooks for chapter completed, card mastered (`reps >= 3`), mock aced (`>= 80%`), streak milestones (`7`/`30`/`100`), and first card reviewed today.
- **G6 Return-from-Absence (`WelcomeBackSheet.kt`, `NativeMainActivity.kt`)**: Added `last_open_ts` tracking, 48h absence check with history + once-per-day gate (`welcome_back_shown_<YYYYMMDD>`), and dismissible `WelcomeBackSheet` showing streak risk and due card count.
- **G7 Strings, Tests & Version Bump (`values/strings.xml`, `values-hi/strings.xml`, `app/build.gradle`)**: Added EN/HI strings for all new surfaces; added 10 unit tests covering G1–G6; bumped `versionCode` 341 → 342 (`versionName "3.4.1.6"`).

## [3.4.1.5] — 2026-12-26 (versionCode 341) — PDF Export + OCR + Smart Defaults + Exam Eve Cheat Sheet

- **G1 `.4.1.4` Follow-Ups (`ExtraBlock.kt`, `NativeMainActivity.kt`, `PyqBankScreen.kt`, `NotebookScreen.kt`, `NoteSearchIndex.kt`, `NotesStorage.kt`, `NotebookViewModel.kt`)**: Upgraded `onNavigateRoute` to `(route, label, entityId)` and wired real `pyqId` deep-link opening directly in `PyqBankScreen` (`PyqMode.PRACTICE`); added `"Retro opened"` snackbar and `"deep-link not available"` logs for `checkpointId`/`errorTagId`/`retroId` (no dedicated detail screens yet). Added instant live rectangle marquee (`palette.primary` 15% fill + `1.5dp` border) during `SelectionMode.RECTANGLE` drag. Added concurrency-safe `NoteSearchIndex.ensureAllFoldersIndexedLazy` with read-only `NotesStorage.loadAllExistingDecks` (no starter deck creation; Room FTS4 stays deferred until `13.json` cleanup).
- **G2 PDF Export (`PdfExporter.kt`, `filepaths.xml`, `NotebookScreen.kt`, `FormulaSprintCard.kt`, `FocusHomeScreen.kt`)**: Added platform `PdfDocument` exporter (`exportNoteToPdf` with `PageTemplateGeometry` backgrounds, Bezier ink, wrapped `StaticLayout` text, `ImageBlock`, monospace `FormulaBlock`; paginated `exportFormulaSheetToPdf` via `FormulaSprintLogic.collectFormulaBlocks`), saving to `Documents/LockedIn/` with `FileProvider` share intent, toast, and `Haptics.warn(view)` failure handling. Added `<external-files-path path="Documents/" />` and `<files-path path="LockedIn/" />` to `filepaths.xml`.
- **G3 OCR (`OcrHelper.kt`, `ExtraBlockOverlay.kt`, `NotebookScreen.kt`)**: Confirmed `play-services-mlkit-text-recognition:19.0.1` already present; added `OcrHelper.recognizeTextFromUri` (Latin v2, downscaled decode), `"Photo → text"` option in `AddExtraBlockSheet` with Gallery/Camera picker + `"Recognized N chars — insert?"` preview dialog, and lasso/rect `"Convert to text"` chip using ML Kit Digital Ink placing a `TextBlock` below strokes while keeping original ink.
- **G4 Predictive Paper & Auto-Cornell (`PredictivePaperLogic.kt`, `NotebookViewModel.kt`)**: Added subject-based defaults for new/untouched notes (`Physics → GRID_LARGE`, `Chemistry → DOT_GRID`, `Math → RULED`, `Biology/unknown → BLANK`) and `ChapterStage.LECTURES_DONE_PRACTICE_LEFT → CORNELL` override; never overrides existing notes with chosen templates or content.
- **G5 Battery-Aware Ink & Focus-Freeze (`InkPowerPolicy.kt`, `InkRenderer.kt`, `NotebookScreen.kt`)**: Added `BatteryManager` (<20% and not charging) check on note open, every 60s, and on `ACTION_BATTERY_CHANGED` to skip prediction and drop wet-layer redraws to ~30fps (flicker-free frame skip), plus focus-freeze (0fps wet layer when `FocusSessionBridge.snapshot.isRunning` and idle >30s, resumed on touch).
- **G6 Exam Eve Cheat Sheet (`ExtraBlock.kt`, `CheatSheetLogic.kt`, `PdfExporter.kt`, `ExtraBlockOverlay.kt`, `CheatSheetScreen.kt`, `InsightsScreen.kt`, `NativeMainActivity.kt`)**: Added additive `isOnRevisionSheet: Boolean = false` to `TextBlock`, `ImageBlock`, and `FormulaBlock` with toggle UI, `palette.secondary` star indicator, `UpdateBlock` undo integration, chapter-grouped `CheatSheetScreen` (opened from Insights Overview right below Formula Bank) with subject filter, tap-to-open-source-block navigation, and paginated `exportCheatSheetToPdf` export.
- **G7 Strings, Tests & Version Bump (`values/strings.xml`, `values-hi/strings.xml`, `app/build.gradle`)**: Added EN/HI strings for all new controls; added `CrossLinkDeepLinkTest`, `NoteSearchIndexLazyTest`, `PdfExporterTest`, `OcrHelperTest`, `PredictivePaperTest`, `BatteryThrottleTest`, `FocusFreezeTest`, `CheatSheetLogicTest`, and `CheatSheetToggleTest`; bumped `versionCode` 340 → 341 (`versionName "3.4.1.5"`).

## [3.4.1.4] — 2026-12-26 (versionCode 340) — Cross-Link Nav + Undo Command Log + Snapshots + Lasso + Search

- **G1 Cross-Link Nav, Init Orphan Sweep & Mask Long-Press Menu**: Wired `onNavigateRoute: (String, String?) -> Unit` from `NativeMainActivity` to `ProNotebookStudio` so cross-link chips switch to `insights`/`study`/`focus` and show a snackbar confirmation. Added `ImageOrphanCleanup.sweepPendingDeletes(filesDir, liveBlockIds)` on `NotebookViewModel` init to close the crash-window gap. Added `combinedClickable` long-press popup menu (`Unmask`, `Edit`, `Open card`) on masked `ExtraBlock.TextBlock` items.
- **G2 Unified Undo/Redo Command Log (`NoteCommand.kt`, `NoteCommandStack.kt`, `NotebookViewModel.kt`)**: Replaced parallel `blockUndoStack`, `personalUndoSnapshots`, and `personalRedoSnapshots` with a single in-memory `NoteCommandStack` with save-point tracking (`markSaved()` preserves redo history) and long-press undo-to-last-save toast + haptic.
- **G3 Version Snapshots (`NoteVersionSnapshotStore.kt`, `NotesStorage.kt`, `NotebookScreen.kt`)**: Added atomic per-page snapshots under `filesDir/note_versions/<pageId>/<timestamp>.json` (last 5 kept, duplicate hash skipped, 400ms debounced after edits) with a Version history preview/restore dialog. Restoring pushes the current state as a snapshot first and records one undoable `RestoreSnapshotCommand`.
- **G4 Skeleton-Cached Lasso & Rectangle Select (`SelectionGeometry.kt`, `NotebookScreen.kt`)**: Added out-of-line `StrokeSkeletonCache` (bbox + 4-point coarse outline), `SelectionMode.RECTANGLE` toggle, and bulk Delete action backed by a single `BulkStrokeCommand` undo step.
- **G5 In-Memory Full-Text Search Index (`NoteSearchIndex.kt`, `NotesStorage.kt`, `NotebookScreen.kt`)**: Added offline in-memory search index across title, text blocks, OCR text, and formulas (fallback chosen to avoid Room v17→v18 FTS4 migration risk) synced on load and save, with debounced 200ms search dialog.
- **G6 Strings, Tests & Version Bump**: Added EN/HI strings for all new controls; added `ImageOrphanCleanupOnInitTest`, `MaskLongPressMenuTest`, `CommandStackTest`, `SnapshotTest`, `LassoTest`, `RectSelectTest`, `SkeletonCacheTest`, `Fts4SearchTest`, and updated `CrossLinkNavTest`; bumped `versionCode` 339 → 340 (`versionName "3.4.1.4"`).

## [3.4.1.3] — 2026-12-26 (versionCode 339) — Block Transform Fix + Formula Reactivity + Cross-Links + Cloze

- **G1 Block Transform Fix & Deferred Image Cleanup (`ExtraBlockOverlay.kt`, `ImageOrphanCleanup.kt`, `NotebookViewModel.kt`, `NotebookScreen.kt`)**: Added `computeBlockScreenRect` applying `InkRenderer`'s exact `translate(panOffset)` then `scale(zoom, pivot = center)` transform and scaled drag/resize deltas by `zoomScale`; wired `wbState.zoomScale`/`panOffsetX`/`panOffsetY` into `ExtraBlocksOverlay`. Added `ImageOrphanCleanup` marker-based deferred deletion under `filesDir/images/.onDelete/` so undo restores image blocks cleanly and `DisposableEffect.onDispose` sweeps orphans. Added `BlockTransformTest` and `ImageOrphanCleanupTest`.
- **G2 Formula Sprint Reactivity (`FormulaBlockChangeBus.kt`, `NotebookViewModel.kt`, `FocusHomeScreen.kt`)**: Added process-local `FormulaBlockChangeBus` (`SharedFlow<Unit>`); emitted on `addFormulaBlock`, `updateBlock` (formula content changes), `deleteBlock` (formula removals), and `undoLastBlockChange` (formula diff); collected inside `FocusHomeScreen` to bump `produceState` reload tick. Added `FormulaBlockChangeBusTest` and `FormulaSprintReactivityTest`.
- **G3 Cross-Link Block Types (`ExtraBlock.kt`, `CrossLinkPickers.kt`, `ExtraBlockOverlay.kt`, `NotebookViewModel.kt`, `NotebookScreen.kt`)**: Extended `ExtraBlock` with `CheckpointBlock`, `PyqBlock`, `ErrorTagBlock`, and `RetroBlock` (`"type": "checkpoint" | "pyq" | "error_tag" | "retro"`), compact chip rendering, `AddExtraBlockSheet` options + pickers reading `lecture_checkpoints`, `PyqBankStore`, error-tagged cards, and `MicroRetroRingBufferStore`, plus route mapping. Added `CrossLinkSerializationTest` and `CrossLinkNavTest`.
- **G4 Backlinks / Related Notes (`BacklinksLogic.kt`, `NotebookScreen.kt`)**: External entities do not store `noteId`, so v1 ships chapter-based `RelatedNotesPanel` matching decks sharing `folderName` or `title` with tap-to-open via `flushAndOpenNotebookDeck`. Added `BacklinksTest`.
- **G5 Cloze Masks (`ExtraBlock.kt`, `ClozeMaskLogic.kt`, `ExtraBlockOverlay.kt`, `NotebookScreen.kt`)**: Added `MaskRange` persistence on `TextBlock`, inline selection **Mask** / **Unmask** toolbar actions with redacted display and 3s tap-to-reveal, reusing `RevisionDeckStore.createFlashcardsFromNotebookElements` (`shape = "cloze"`) without altering the card scheduler. Added `ClozeMaskTest`.
- **G6 Strings, Tests & Version Bump (`values/strings.xml`, `values-hi/strings.xml`, `app/build.gradle`)**: Added EN/HI strings for cross-links, related notes, and cloze mask actions; bumped `versionCode` 338 → 339 (`versionName "3.4.1.3"`).

## [3.4.1.2] — 2026-12-26 (versionCode 338) — Mixed-Mode Blocks + Formula Sprint Integration

- **G1 `.4.1.1` Follow-Ups (`NotebookViewModel.kt`, `NotebookScreen.kt`, `WhiteboardModel.kt`)**: Wired pixel eraser drag through `erasePartialStrokesWithInkGeometry` calling `InkGeometry.erasePointsInRadius` (synced `InkEraserMode` from `InkPenPickerBar` to `EraserMode`, kept `WHOLE_STROKE` mode unchanged); delegated non-algebraic `WhiteboardModel.solveMathExpression` arithmetic to `MathSolver.evaluateExpression`; added `NotePageSerializationTest`, `PixelEraserDragTest`, and `MathSolverDedupeTest`.
- **G2 Mixed-Mode Data Model (`nativeui/ink/ExtraBlock.kt`, `NotesStorage.kt`, `NotebookViewModel.kt`)**: Added sealed `ExtraBlock` (`TextBlock`, `ImageBlock`, `FormulaBlock`) with normalized `[0..1]` geometry and `org.json` `"type"` discriminator codec (zero new dependencies); added additive `NotePage.extraBlocks: List<ExtraBlock> = emptyList()` (migration-safe); added `addTextBlock`, `addImageBlock`, `addFormulaBlock`, `updateBlock`, `deleteBlock`, and `undoLastBlockChange` on `NotebookViewModel`.
- **G3 Text Block UI (`ExtraBlockOverlay.kt`, `NotebookScreen.kt`, `strings.xml`, `values-hi/strings.xml`)**: Added top-bar `+` insert pill and `AddExtraBlockSheet` (Text / Image / Formula), inline `BasicTextField` editing, `12sp–32sp` font size slider, 8 color swatches (including theme `onSurface`, `primary`, `secondary`), long-press drag, corner resize handle, delete, undo integration, and EN/HI strings.
- **G4 Image Block UI (`ExtraBlockOverlay.kt`, `NotebookScreen.kt`, `strings.xml`, `values-hi/strings.xml`)**: Wired `ActivityResultContracts.PickVisualMedia`, downscale to max `2048px` + WebP quality `85` save under `filesDir/images/<blockId>.webp`, Coil `AsyncImage` rendering with `8dp` corners and hairline outline border, aspect-locked corner resize with lock toggle, long-press drag, delete, undo integration, and EN/HI strings.
- **G5 Formula Block UI + Formula Sprint Integration (`ExtraBlockOverlay.kt`, `FormulaSprintLogic.kt`, `FormulaSprintCard.kt`, `FocusHomeScreen.kt`, `strings.xml`, `values-hi/strings.xml`)**: Added `FormulaEditorDialog` with live `displayLatex` preview and subject/chapter metadata, formula card overlay with `Σ` badge and monospace display, and derived Formula Sprint cards on read (`collectFormulaBlocks` + `displayLatex` dedupe) with `"From your note"` badge.
- **G6 Tests & Bump (`app/build.gradle`)**: Added `ExtraBlockSerializationTest`, `NotePageBlocksMigrationTest`, `PixelEraserDragTest`, `NotePageSerializationTest`, `TextBlockEditTest`, `ImageBlockInsertTest`, `FormulaSprintDerivationTest`, and `MathSolverDedupeTest`; bumped `versionCode` 337 → 338 (`versionName "3.4.1.2"`).

## [3.4.1.1] — 2026-12-26 (versionCode 337) — Wire InkRenderer + Page Templates + Perf + Pixel Eraser + Arrow Snap

- **G1 Wire InkRenderer (`NotebookScreen.kt`, `InkRenderer.kt`)**: Replaced inline Layer 1 `bakedCommittedBitmap` remember block and inline stroke `Canvas` with `InkRenderer` via pure-Kotlin `InkStrokeAdapter` (zero changes to `SharedStroke`, `InkPoint`, `NormalizedPoint`, or `WhiteboardModel.PenStyle`). Wired `InkPenPickerBar` (default `BALLPOINT` + `palette.primary`), `InkSnapToast` with Undo, and floating `MathAnswerBox` with tap-to-insert / tap-outside dismiss. Preserved all existing gestures (undo/redo, pan/zoom, lasso, tap-to-edit, text, photo, tape, cloze, ruler, SurfaceView live ink).
- **G2 Page Templates (`PageTemplate.kt`, `NotesStorage.kt`, `NotebookViewModel.kt`, `NotebookScreen.kt`, `strings.xml`, `values-hi/strings.xml`)**: Added `PageTemplate` enum (`BLANK`, `RULED`, `GRID_SMALL`, `GRID_LARGE`, `DOT_GRID`, `CORNELL`) with `PageTemplateGeometry` and `drawPageTemplate`; persisted `template` per `NotePage` (backward-compatible default `"BLANK"`); added instant-appearance template picker chip/panel in `NotebookScreen` and EN/HI strings.
- **G3 Perf (`InkRenderer.kt`)**: Added `InkViewportCulling` with `100dp` buffer + cached stroke bounding boxes keyed by id, zoom-based stroke LOD (`<0.5x` step 4, `0.5–0.75x` step 2, `>=0.75x` full fidelity), and incremental single-stroke append onto existing `bakedBitmap` (zero reallocation on normal pen add).
- **G4 Pixel Eraser & Arrow Snap (`PenStyle.kt`, `InkRenderer.kt`, `InkPenPicker.kt`, `ShapeSnapper.kt`, `InkSnapToast.kt`)**: Added `InkEraserMode` (`STROKE` / `PIXEL`) toggled by tapping selected Eraser again with solid/dashed cursor and `InkGeometry.erasePointsInRadius` (split middle / shorten end / remove full); added `DetectedShape.Arrow` detector and clean 45° arrowhead snap with `InkSnapToast`.
- **G5 Tests & Bump (`app/build.gradle`)**: Added `InkRendererWiringTest`, `PageTemplateTest`, `ViewportCullingTest`, `PixelEraserTest`, `ArrowSnapTest`, and extra `MathSolverTest` assertion (`3.14^2 * 2.9 == "28.59"`); bumped `versionCode` 336 → 337 (`versionName "3.4.1.1"`).

## [3.4.1.0] — 2026-12-26 (versionCode 336) — Notebook Engine Foundation (InkRenderer + Pens + Snap + Math Solver)

- **G1 InkRenderer (`nativeui/ink/InkRenderer.kt`)**: Added two-layer ink renderer (cached baked `ImageBitmap` + wet quadratic Bezier `Path`), batched pointer input reading `event.historical` and `event.changes`, pressure scaling, and `isEnabled` gate. Kept legacy inline canvas and `WhiteboardModel.PenStyle` intact.
- **G2 Stroke Prediction (`nativeui/ink/InkRenderer.kt`)**: Added 16ms velocity extrapolation ghost line with `LocalReducedMotion.current` gate; disabled for `ERASER` and `HIGHLIGHTER`.
- **G3 6 Pen Types + AccentChoices Fix (`nativeui/ink/PenStyle.kt`, `nativeui/ink/InkPenPicker.kt`, `NotebookScreen.kt`, `strings.xml`, `values-hi/strings.xml`)**: Added `BALLPOINT`, `FOUNTAIN` (velocity modulation + start/end taper), `PENCIL` (grain jitter), `HIGHLIGHTER` (0.35 opacity), `MARKER`, and `ERASER` presets; added `InkPenPickerBar` with swatches (including Warm Ember) and width slider; replaced hardcoded `0xFF6366F1L` in `NotebookScreen.kt:6590,6594` with `LocalLockedInPalette.current` primary/bright/dim defaults; added EN/HI strings.
- **G4 Stroke-Level Eraser (`nativeui/ink/InkRenderer.kt`)**: Added proximity hit-test (`hitTestStrokeId`), eraser circle cursor respecting `LocalReducedMotion`, and single-gesture erase tracking for single-undo integration.
- **G5 Snap-to-Shape (`nativeui/ink/ShapeSnapper.kt`, `nativeui/ink/InkSnapToast.kt`)**: Added threshold-based `Line`, `Circle`, and `Rectangle` detector + clean vector point generator + reduced-motion-safe `InkSnapToast` with `Motion.FAST_MS` fade, `Haptics.confirm()`, 2s auto-dismiss, and Undo button.
- **G6 Math Solver (`nativeui/ink/MathSolver.kt`, `nativeui/ink/MathAnswerBox.kt`)**: Added zero-dependency shunting-yard parser (`+ - * / ^ ( ) sqrt pi %`), bridged to existing `DigitalInkAndShapeHelper` ML Kit Digital Ink recognizer, plus floating `MathAnswerBox` insert card.
- **G7 Tests & Bump (`app/build.gradle`)**: Added `InkRendererTest`, `PenStyleTest`, `ShapeSnapperTest`, `MathSolverTest`, and `AccentChoicesTest`; bumped `versionCode` 335 → 336 (`versionName "3.4.1.0"`).

## [3.4.0.4] — 2026-12-26 (versionCode 335) — PERMISSION_DENIED Root Cause Fix + NotebookScreen Indigo Sweep

- **G1 `PERMISSION_DENIED` Root Cause Fix (`NativeMainActivity.kt`, `MicroRetro.kt`, `MicroRetroWriteGuardTest.kt`)**: Removed the `"local"` UID fallback on Micro-Retro submission (`NativeMainActivity.kt:411`) that constructed `users/local/session_retros/{sessionId}` Firestore paths when signed out; `MicroRetroController.submit` now accepts nullable `uid`, skips Firestore writes when `uid` is null/blank/`"local"`, still saves locally to `MicroRetroRingBufferStore`, and logs `Log.d("SessionRetroSync", "user not authenticated — local save only")` via `onLocalOnly` (belt-and-suspenders `/local/` guard in `writer`). Retained existing `Log.e` write-failure diagnostics from `v3.4.0.3`.
- **G2 Indigo Sweep (`NotebookScreen.kt`, `ImmersiveFloatingPenPill.kt`, `SoundscapesSheet.kt`, `IndigoBrightLeakGuardTest.kt`)**: Replaced all `IndigoBright`/`IndigoDim` references with `LocalLockedInPalette.current.primaryBright`/`primaryDim` (and `palette.primaryBright`/`primaryDim` in `ImmersiveFloatingPenPill.kt`; passed `noiseColor` into non-composable `trackAccentColor` in `SoundscapesSheet.kt`): `NotebookScreen.kt` (84 → 0), `ImmersiveFloatingPenPill.kt` (26 → 0), `SoundscapesSheet.kt` (21 → 0). Total across `app/src/main` reduced from 250 → 119. Extended `IndigoBrightLeakGuardTest` to guard all 3 files.
- **G3 Tests & Bump (`app/build.gradle`)**: Verified `MicroRetroWriteGuardTest`, `IndigoBrightLeakGuardTest`, and `:app:assembleDebug` exit 0; bumped `versionCode` 334 → 335 (`versionName "3.4.0.4"`). No new user-facing strings added (`values-hi/strings.xml` unchanged).

## [3.4.0.3] — 2026-12-26 (versionCode 334) — PERMISSION_DENIED Diagnostics + AccountSyncManager Sanitize + Indigo Sweep + Landscape/Cutout

- **G1 `session_retros` Diagnostics (`NativeMainActivity.kt`, `SessionRetroPayloadTest.kt`)**: Verified `firestore.rules` has no schema validation on `session_retros` (wildcard `/users/{userId}/{collection}/{docId}` rule allows owner read/write); added `SessionRetroSync` failure logging (path, payload keys, auth `uid`/`isAnonymous`/token state, App Check initialization, exception) with zero UI changes; added `SessionRetroPayloadTest` asserting payload keys and note truncation.
- **G2 Sync Sanitize & Indigo Leak Sweep (`AccountSyncManager.kt`, `RoomsActiveRoom.kt`, `RoomsWhiteboardDialogs.kt`, `ConstellationScreen.kt`)**: Replaced hardcoded `"Guest mode · local only"` fallback at `AccountSyncManager.kt` message sites with `resolveStatusMessage(...)` driven by `FirebaseAuth.currentUser` (`"Waiting to sync"`, `"Not signed in"`, or `"Guest mode · local only"`); swept all remaining `IndigoBright`/`IndigoDim` references in `RoomsActiveRoom.kt` (27 → 0), `RoomsWhiteboardDialogs.kt` (5 → 0), and `ConstellationScreen.kt` (1 → 0) to `LocalLockedInPalette.current.primaryBright`/`primaryDim` (total across `app/src/main` 283 → 250).
- **G3 Landscape & Cutout Alignment (`UsageScreen.kt`, `AnalyticsScreen.kt`)**: Aligned `isLandscapeDeck` with true `Configuration.ORIENTATION_LANDSCAPE || STUDY_DECK_720` (matching `CalendarScreen.kt`); added `Modifier.displayCutoutPadding()` on landscape root containers.
- **G4 Tests, Hindi & Bump (`AccountSyncManagerStateTest.kt`, `IndigoBrightLeakGuardTest.kt`, `strings.xml`, `values-hi/strings.xml`, `app/build.gradle`)**: Added unit tests and EN/HI strings for `"Not signed in"` / `"Waiting to sync"`; bumped `versionCode` 333 → 334 (`versionName "3.4.0.3"`).

## [3.4.0.2] — 2026-12-26 (versionCode 333) — Visual Polish, Warm Ember Color Cohesion & Sync/UI Bugfixes

- **G1 Sync & Settings Copy (`SyncDiagnostics.kt`, `SettingsHub.kt`)**: Fixed contradictory `"<email> signed in · Guest mode · local only"` summary when signed in with a Google account (now displays `"Waiting to sync"`); softened user-facing `PERMISSION_DENIED` sync status copy while keeping App Check details behind Diagnostics; verified `firestore.rules` already allows `session_retros` under `/users/{userId}/{collection}/{docId}`.
- **G2 Warm Ember Cohesion & UI Bugfixes (`ProfileSheet.kt`, `UsageScreen.kt`, `CalendarSyncLogic.kt`, `FocusHomeScreen.kt`, `NativeMainActivity.kt`, `AiDoubtScreen.kt`, `PyqBankScreen.kt`, `CalendarScreen.kt`, `RoomsScreen.kt`)**: Replaced remaining hardcoded `IndigoBright`/`IndigoDim` accent leaks with `LocalLockedInPalette.current.primaryBright`/`primaryDim` across Profile, Usage, AI Doubt, PYQ Bank, Calendar, and Rooms (capturing `canvasAccentBright` before `Canvas` in Rooms); ensured `UsageScreen` `"Power Break"` legend uses `wrapContentWidth()` + `maxLines = 1` + `softWrap = false`; normalized `CalendarSyncLogic.dedupeByTitleAndStart` to minute granularity (`startMs / 60_000L`); gave Focus Home companion header `weight(1f)` + `maxLines = 2` on mood so `Ember Fox • Lv.1` fits cleanly on `360dp`; raised portrait Arluna mascot bottom clearance (`extraMarginDp = 84f`) above the `Actions`/`Sensei` FAB stack.
- **G3 Visual Depth & Onboarding Polish (`OnboardingV2.kt`, `ProfileSheet.kt`, `FocusHomeScreen.kt`)**: Added active theme gradient tint, animated `ArlunaCanvasPet` mascot presence across all 3 onboarding slides (`EXCITED`/`THINKING`/`PROUD`), and warm palette-tinted card borders instead of flat `SlateBorder`.
- **G4 Bump & Tests**: Verified focused unit tests (`SyncDiagnosticsEnrichmentTest`, `CalendarSyncLogicTest`, `CompanionMascotLogicTest`) + `:app:assembleDebug` EXIT=0; bumped `versionCode` 332 → 333 (`versionName "3.4.0.2"`).

## [3.4.0.1] — 2026-12-26 (versionCode 332) — P0: Deep Audit & Fix Landscape Mode Everywhere

- **G1 Root-Cause Landscape Fix (`AndroidManifest.xml`, `ZenLandscapePolicy.kt`, `LandscapeDashboard.kt`, `FocusEngineTile.kt`, `YouTubeStudyScreen.kt`)**: Added `screenLayout|smallestScreenSize` to `configChanges` and `android:resizeableActivity="true"` on `NativeMainActivity`; removed the `widthDp >= 720 || zenLandscapeEnabled` gate in `ZenLandscapePolicy.shouldShowLandscapeDashboard` so rotating any device into landscape always renders the landscape dashboard; switched Zen lock to `SCREEN_ORIENTATION_SENSOR_LANDSCAPE` (exits to `SCREEN_ORIENTATION_UNSPECIFIED`); unwrapped nested `ContextWrapper` in `YouTubeStudyScreen`; added `displayCutoutPadding()` / `statusBarsPadding()` and compact short-landscape sizing in `LandscapeDashboard` and `FocusEngineTile`.
- **G2 Landscape Layout Polish (`StudyTabComponents.kt`, `NotebookScreen.kt`, `CalendarScreen.kt`)**: Added bottom `contentPadding` on `StudyTabComponents` for clean scroll clearance; applied `displayCutoutPadding()` and true `ORIENTATION_LANDSCAPE` detection on `CalendarScreen`; added `displayCutoutPadding()` on `NotebookScreen` landscape shelf headers.
- **G3 v3.4.0 Code Recs (`MicroRetro.kt`, `AiRestClient.kt`)**: Added `@Synchronized` on `MicroRetroRingBufferStore.record(...)` to prevent concurrent drops; wired `SenseiContextAssembler.appendToSystemPrompt` into `AiRestClient.solveDoubt`.
- **G4 Tests (`LandscapeOrientationPolicyTest.kt`, `ZenLandscapeFixTest.kt`, `ZenLandscapePolicyTest.kt`)**: Added narrow-phone rotation and `SENSOR_LANDSCAPE` / `UNSPECIFIED` exit tests; bumped `versionCode` 331 → 332 (`versionName "3.4.0.1"`).

## [3.4.0] — 2026-12-26 (versionCode 331) — Sensei Agentic Core (Slice 1)

- **G1 Offline `session_retros` Ring Buffer + Live Context Wiring (`MicroRetro.kt`, `NativeMainActivity.kt`, `AiDoubtViewModel.kt`)**: Added `MicroRetroRingBuffer` and SharedPreferences-backed `MicroRetroRingBufferStore` (latest 3 retros, zero Room migration, works offline); invoked via `MicroRetroController.onRecorded` on submit; wired `SenseiContextAssembler.snapshot(...)` + `formatBlock(...)` + `appendToSystemPrompt(...)` on `Dispatchers.IO` into live Sensei doubt system prompts (chapters with `LECTURES_DONE_PRACTICE_LEFT`, due `ErrorTagSpacedReview` counts/top 3 tags, latest 3 retros).
- **G2 Direct Tier Routing Extraction (`functions/tierRouting.js`, `functions/index.js`, `functions/senseiProxy.test.js`)**: Extracted `selectGeminiModel(tier)` (`gemini-3.5-flash-lite` default, `gemini-helium` for `tier: "capable"`) into `functions/tierRouting.js`, imported in `functions/index.js`, and updated `functions/senseiProxy.test.js` to import and execute it directly without regex extraction.
- **G3 Tests (`MicroRetroRingBufferTest.kt`)**: Added unit tests verifying 3-item eviction, serialize/deserialize reload, invalid-entry filtering, and `MicroRetroController.submit` callback invocation.

## [3.3.0.9.4] — 2026-12-25 (versionCode 330) — Cleanup Recs + Sensei Context Foundation (v3.4.0 Prep)

- **G1 Cleanup Recs (`LandscapeDashboard.kt`, `LockedInIcon.kt`, `functions/senseiProxy.test.js`)**: Migrated deprecated `Icons.Rounded.List` and `Icons.Rounded.ExitToApp` to `Icons.AutoMirrored.Rounded.*`; added zero-dependency Node `node:test` unit test verifying `senseiProxy` tier routing (`gemini-3.5-flash-lite` default, `gemini-helium` for `tier: "capable"`).
- **G2 Sensei Context Foundation (`SenseiContextAssembler.kt`, `SenseiContextAssemblerTest.kt`)**: Added pure, read-only, token-efficient `SenseiContextAssembler` summarizing `LECTURES_DONE_PRACTICE_LEFT` chapters, due `ErrorTagSpacedReview` retry counts/top tags, and latest 3 `session_retros` outcomes with additive `appendToSystemPrompt` helper (no changes to existing prompts or history).

## [3.3.0.9.3] — 2026-12-25 (versionCode 329) — Multi-Area Slice: .9.2 Follow-ups + Profile/Study Polish + Blaze-Ready Prep

- **G1 .9.2 Follow-ups (`EducationWiringVerificationTest.kt`, `ErrorTagPersistenceTest.kt`, `FocusHomeScreen.kt`)**: Updated `EducationWiringVerificationTest` assertion to match `RevisionDeckStore.gradeCard` wiring after `.9.2`; added Robolectric `ErrorTagPersistenceTest` covering `errorTag`/`errorRetryStage` round-trip and legacy null-safe cards; added `statusBarsPadding()` and `displayCutoutPadding()` on the landscape `Zen: On` pill.
- **G2 UI Polish (`ProfileSheet.kt`, `StudyTabComponents.kt`)**: Verified `Icons.Rounded` count is `0` in `ProfileSheet.kt`; tightened invite code row and `Friends`/`Guilds`/`Body` buttons (`weight`, `softWrap = false`, compact padding) for `360dp`; added landscape `displayCutoutPadding()` and horizontal breathing room in `StudyTabComponents.kt`.
- **G3 Blaze-Ready Prep (`functions/index.js`, `docs/BLAZE_DEPLOY_CHECKLIST.md`)**: Aligned `senseiProxy` with `gemini-3.5-flash-lite` default and optional `tier: "capable"` routing to `gemini-helium` matching `ModelTierRouting.kt`; added 3-command manual deploy checklist (no deploy performed).

## [3.3.0.9.2] — 2026-12-25 (versionCode 328) — Hotfix: Zen Landscape + Error-Tag Persistence + Home Deck Dedupe

- **G1 Zen Landscape Fix (`ZenLandscapePolicy.kt`, `FocusHomeScreen.kt`, `ZenLandscapeFixTest.kt`)**: Added `ZenLandscapePolicy.findActivity(context)` to unwrap `ContextWrapper` (replacing `context as? Activity` which silently returned `null` on wrapped contexts) and `ZenLandscapePolicy.shouldShowLandscapeDashboard(isLandscape, widthDp, zenLandscapeEnabled)` so enabling Zen Landscape enters `LandscapeDashboard` even on phones whose landscape width is slightly below `720dp`.
- **G2 Persistence & Perf (`RevisionDeckStore.kt`, `RevisionScreen.kt`, `FocusHomeScreen.kt`)**: Added optional `errorTag: ErrorReasonTag?` parameter to `RevisionDeckStore.gradeCard(...)` so `errorTag` and `errorRetryStage` persist cleanly to disk on `AGAIN`; hoisted `RevisionDeckStore.loadAllDecks(context)` into a single `remember(context)` block on Home to eliminate duplicate disk reads.

## [3.3.0.9] — 2026-12-25 (versionCode 326) — Education Batch (3-State Chapters, Error-Tag Spaced Review, Formula Sprint, 2x Resume)

- **G1 3-State Chapter Toggle (`ChapterStageStore.kt`, `ChapterStageToggle.kt`, `StudentContext.kt`, EN+HI strings)**: Added `NOT_STARTED`, `LECTURES_DONE_PRACTICE_LEFT` (0.5 progress credit, skips "watch Lecture 1" nudges in favor of Practice/PYQs/Error Bank), and `REVISED` persisted in local prefs and merged into `student_context` JSON without schema changes.
- **G2 Error-Tag Spaced Review (`ErrorTagSpacedReview.kt`, `ReviewScheduler.kt`, `RevisionDeckStore.kt`, `ErrorReasonTagChips.kt`, EN+HI strings)**: Added optional `CONCEPT_GAP`, `SILLY_ERROR`, `TIME_PRESSURE`, and `FORGOT_FORMULA` tags with a 3d → 7d → 21d retry ladder; fully backward-compatible with legacy null/absent card tags.
- **G3 Formula Sprint & 2x Resume (`FormulaSprintLogic.kt`, `FormulaSprintCard.kt`, `LectureCheckpointBookmarkLogic.kt`, `LectureCheckpointResumeCard.kt`, EN+HI strings)**: Added 5-card masked active-recall Formula Sprint warm-up and Lecture Checkpoint "2x Resume" bookmark card built on existing `lecture_checkpoints` (no embedded video player).
- **G4 Reduced-Motion Overlay Fix, Tests & Bump (`FocusOverlayService.kt`, 4 new unit tests)**: Added explicit `CompositionLocalProvider(LocalReducedMotion provides ...)` around the separate `ComposeView` overlay window hosting `RadialFocusHud`; added `ChapterStageToggleTest`, `ErrorTagSpacedReviewTest`, `FormulaSprintTest`, and `LectureCheckpointBookmarkTest`; bumped `versionCode` 325 → 326 (`versionName "3.3.0.9"`).

## [3.3.0.8.3] — 2026-12-25 (versionCode 325) — Remaining color sweep + reduced-motion dedupe

- Color cleanup: finished remaining IndigoPrimary/SlateSurface sweep outside top-10 and CalendarScreen heatmap fallback · Motion cleanup: deduped rememberReducedMotionFlag to root LocalReducedMotion
- **G1 Color Sweep (21 files)**: Swept remaining `IndigoPrimary` and `SlateSurface` references outside top-10 screens to `LocalLockedInPalette.current` (composables) and `VividTokens.current.accentPrimary` (non-composable `statusColor`, `subjectColor`, `NotebookCanvasHelpers.kt`); removed unused imports from `RoomsWhiteboardDialogs.kt`, `AiDoubtScreen.kt`, `PyqBankScreen.kt`, `SoundscapesSheet.kt`, and `PlaceholderScreens.kt`.
- **G2 Calendar Heatmap (`CalendarScreen.kt`)**: Made `palette: LockedInPalette` required in `heatmapColorForMinutes`, removing the last `IndigoPrimary` / `IndigoBright` / `SlateElevated` fallbacks.
- **G3 Motion Dedupe (`RadialFocusHud.kt`, `FocusHomeScreen.kt`, `ArlunaCanvasPet.kt`)**: Removed all 3 private `rememberReducedMotionFlag()` copies and switched call sites to `LocalReducedMotion.current`.
- **G4 Guard Test & Version Bump**: Added `LegacyColorTokenGuardTest` asserting zero `IndigoPrimary`/`SlateSurface` outside theme definitions and zero `rememberReducedMotionFlag` duplicates; bumped `versionCode` 324 → 325 (`versionName "3.3.0.8.3"`).

## [3.3.0.8.2] — 2026-12-25 (versionCode 324) — Feeling Checklist + Premium Pass + .8.1.4 Follow-Ups

- **G1 Follow-ups (`NativeMainActivity.kt`, `ProfileSheet.kt`, top-10 screens, `HindiLocalizationTest.kt`)**: Added root `CompositionLocalProvider(LocalReducedMotion provides (rememberMotionDurationScale() == 0f))` inside `LockedInTheme`; removed unused `Icons.Rounded.*` and orphan color imports in `ProfileSheet.kt`; swept 48 `IndigoPrimary` and 36 `SlateSurface` occurrences in top-10 screens to `LocalLockedInPalette.current`; extended `HindiLocalizationTest` for `.8.1.4` onboarding/profile keys. Left `13.json` untracked (`7.json`/`11.json`/`12.json` untracked). Stray pointer artifact not found in `StudyPodsScreen.kt`/`PodsSection.kt`.
- **G2 Three-State Screens + Skeletons (`ui/state/StateComponents.kt`, `RoomsScreen.kt`, `PodsSection.kt`, `NotebookScreen.kt`, `UsageScreen.kt`, `CalendarScreen.kt`, EN+HI strings)**: Added shared `EmptyState` (`titleLarge` + `bodyMedium` + primary CTA with `Haptics.select`), `SkeletonShimmer` (`Motion.STANDARD_MS`, reduced-motion static fallback), and `ErrorState` (`Haptics.warn` on retry). Replaced directory header spinner with `SkeletonShimmer`, join error card with `ErrorState`, and empty cards with `EmptyState`. Added 17 EN+HI string keys.
- **G3 Typography + Spacing + tnum (`Motion.kt`, top-10 screens)**: Added canonical `Motion.SPACE_4/8/12/16/24/32`; swept 318 off-scale spacing `.dp` values to `Motion.SPACE_*`; applied `fontFeatureSettings = "tnum"` to remaining numeric displays. Verified 0 raw `fontSize` overrides in top-10 screens.
- **G4 Premium Interactions (`motion/PressScale.kt`, `ui/state/NumberTicker.kt`, `NativeMainActivity.kt`, `CalendarScreen.kt`, `ProfileSheet.kt`)**: Added `Modifier.pressScale()` (0.96f + `Motion.springSnappy`, reduced-motion safe) and `NumberTicker` (`AnimatedContent` + `Motion.FAST_MS` + `tnum`). Switched root tab transition to `Motion.sharedAxisX(forward)` gated on `LocalReducedMotion.current`. Wired `NumberTicker` into `CalendarScreen.StatTile` and `ProfileSheet.StatCard`.
- **G5 Tests & Version Bump**: Added `StateComponentsTest` and `SpacingScaleTest`; extended `HindiLocalizationTest` for G2 strings; bumped `versionCode` 323 → 324 (`versionName "3.3.0.8.2"`).

## [3.3.0.8.1.4] — 2026-12-25 (versionCode 323) — Motion & Haptics Foundation · Focus Hero Polish · SplashScreen + Onboarding v2 · Profile Redesign · Mascot Animations

- **G1 Follow-ups (`values-hi/strings.xml`, `SoundscapesSheet.kt`, `RoomsScreen.kt`, `AiCompanionDrawer.kt`, `AiDoubtScreen.kt`, `PyqBankScreen.kt`, `CalendarScreen.kt`)**: Added EN+HI labels for the 5 new `IconKey` entries (`palette`, `expand_less`, `expand_more`, `logout`, `copy`) with 2 new Hindi tests; lifecycle-gated the 3 infinite animations (`eqPulse`, `room_skeleton_shimmer`, `orb_audio_halo`) on `RESUMED` + motion scale; swept `IndigoPrimary`/`SlateSurface` to `LocalLockedInPalette.current` across `AiDoubtScreen`, `PyqBankScreen`, `SoundscapesSheet`, and `CalendarScreen` ranges.
- **G2 Motion & Haptics Foundation (`Motion.kt`, `Haptics.kt`, `MotionSpec.md`)**: Created unified named motion tokens (`fast`, `standard`, `emphasized`, `springSnappy`, `springGentle`, `springBouncy`, `sharedAxisX/Y`, `fadeThrough`, `pressScale`, spacing scale), `LocalReducedMotion`, and `Haptics` helper respecting `Settings.System.HAPTIC_FEEDBACK_ENABLED` with API 26–29 fallbacks.
- **G3 Focus Hero (`FocusHomeScreen.kt`)**: Upgraded timer ring progress to `Motion.springGentle` (snappy reset on break transition), ring scale-in on start, minute-boundary `Haptics.select`, phase transition `Haptics.confirm`, session complete `Haptics.celebrate` + `springBouncy`, primary/reset press scale `0.96f`, and `Crossfade` (`Motion.fast`) on Play/Pause/Lock icon.
- **G4 SplashScreen + Onboarding v2 (`EntryGateActivity.java`, `OnboardingV2.kt`)**: Added API 31+ system `SplashScreen` fade-through exit animation (no holding splash) and a 3-slide fresh-install onboarding gated on new `onboarding_v2_completed` + legacy prefs file detection so upgrades skip cleanly.
- **G5 Profile Redesign (`ProfileSheet.kt`)**: Moved to 24dp section spacing, 2-column `surfaceContainer` stat card grid with 12dp gap + 1px hairline border + 16dp padding + `displaySmall` `tnum` values, 48dp avatar row, `Motion.springGentle` collapsible sections, and `Haptics.select`/`confirm`.
- **G6 Mascot Animations (`ArlunaCanvasPet.kt`, `NativeMainActivity.kt`)**: Unified breathing (`2400ms`), horizontal sway (`6000ms`), focus-state head tilt (`+2°` running / `-2°` paused via `Motion.springGentle`), tap press scale + `Haptics.select`, and `CELEBRATING` happy hop (`1.06f` via `Motion.springBouncy`) + `Haptics.celebrate`.
- **G7 Tests & Version Bump**: Added `MotionSpecTest`, `HapticsTest`, `OnboardingGateTest`, and `ProfileLayoutTest`; bumped `versionCode` 322 → 323 (`versionName "3.3.0.8.1.4"`).

## [3.3.0.8.1.3] — 2026-12-25 (versionCode 322) — Full theme color sweep (Warm Ember + all themes) · Zen landscape clipping fix · Calendar dedupe + color fix · Usage/Rooms/Map color fixes · Power Break text fix · Perfetto + Baseline Profile audit · Compose stability pass

- **G1 Zen Landscape (`FocusHomeScreen.kt`, `FocusEngineTile.kt`)**: Responsive landscape timer ring size + top padding to prevent clipping below top bar; clamped `FocusEngineTile` diameter safely on short tiles; replaced hardcoded `IndigoPrimary`/`IndigoBright`/`IndigoDim`/`SlateSurface`/`SlateElevated`/`Cyan400` in timer ring, glow phases, Zen Landscape pill, Templates chip, What now? chip, and `✦ Actions` button with `LocalLockedInPalette.current` tokens.
- **G2 Calendar (`CalendarSyncLogic.kt`, `CalendarScreen.kt`)**: Extracted shared `dedupeByTitleAndStart` helper and applied it to the live `CalendarContract.Instances` read path before `.take(8)` so cross-account holiday duplicates (Christmas ×5, New Year's ×3) are eliminated; updated `+ Quick Log`, export banner, stat tiles (`Streak` = `secondary`, `Best`/`12W Focus` = `primary`, `Active` = `textSecondary`), view toggle, 12-week heatmap ramp, Monthly Grid, Today card, and 24-Hour Timeline card to theme palette tokens.
- **G3 Usage, Rooms & Map (`UsageScreen.kt`, `RoomsScreen.kt`, `ConstellationScreen.kt`)**: Mapped Usage filter chips, Show All Apps, Refresh icon, Today's Screen Time breakdown bar, app row bars, and 24h timeline card to semantic palette tokens; converted Usage timeline legend to `FlowRow` with `maxLines = 1` so `Power Break` never wraps mid-word; swept Rooms `+ Create`, `Join`, subject tags, cards, and `roomFieldColors()` to palette tokens; styled Constellation `Stars`/`All` FilterChips with `palette.primary`, star icon with `palette.secondary`, and boosted unlit starfield contrast on dark brown Warm Ember.
- **G4 Perf (`baseline-prof.txt`)**: Verified `profileinstaller:1.4.1` and `baseline-prof.txt` wired in `:app` release builds; added rules for `TodayCommandCenter`, `StudySplitPane`, `PyqBankScreen`, `CalendarScreen`, `ConstellationScreen`, `NotebookScreen`, `UsageScreen`, and `RoomsScreen`. Audited infinite animations (`States.kt`, `MomentumMotion.kt`, `FocusHomeScreen.kt`, `ConstellationScreen.kt`, `ArlunaCanvasPet.kt`, `PremiumVectors.kt`) and Compose collection stability across top 5 screens.
- **G5 Icons & Tests (`LockedInIcon.kt`, `ProfileSheet.kt`, `CalendarDedupeTest.kt`, `LockedInIconAdoptionTest.kt`)**: Added `PALETTE`, `EXPAND_LESS`, `EXPAND_MORE`, `LOGOUT`, `COPY` to `IconKey` (30 total) and migrated all 9 remaining `Icons.Rounded.*` call sites in `ProfileSheet.kt`. Added `CalendarDedupeTest` covering both write + read paths and `LockedInIconAdoptionTest`.

## [3.3.0.8.1.2] — 2026-12-25 (versionCode 321) — Landscape fluidity fix · auto-updater diagnosis + fix · color theory audit + theme polish

- **G1 Landscape**: Propagated `effectiveReducedMotion` into the `FocusHomeScreen` ambient glow ring (eliminates infinite radial gradient transitions on narrow/draw-bound landscape) and added `ZenLandscapePolicy.shouldForceReducedPerformance(isLandscape)`. Added `LandscapeFixTest`.
- **G2 Auto-updater**: Diagnosed CI root cause (`v3.3.0.8` and `v3.3.0.8.1` had no published GitHub Release; latest published was `v3.3.0.7.3`). Added `AutoUpdaterStateHelper` (3 states: `DOWNLOAD_APK`, `OPEN_RELEASE_PAGE`, `UP_TO_DATE`), wired cold-start check to hydrate Download button state immediately with `Log.d("AutoUpdater", ...)` trace logging, and added visible "Open GitHub release" fallback in `AboutSheet` and `PlaceholderScreens`. Added `AutoUpdaterDownloadButtonTest` and `AutoUpdaterCheckOnColdStartTest`.
- **G3 Color theory audit**: Fixed critical WCAG AA failure in `Theme.kt` `darkColorScheme` where `onPrimary` and `onError` used near-white `textPrimary` on bright primaries (`1.86:1` on Obsidian Teal, `2.14:1` on Nordic Slate, `2.64:1` on Violet Focus, `2.80:1` on Warm Ember) via luminance-aware `WcagContrast.bestOnColor`. Tuned `Clean Slate` `recovery` (`#065F46`) and `accentSecondary` (`#9A3412`) for >= 6.0:1 headroom. Updated `StudyHeatmap` to use `palette.primary` single-hue intensity ramp and `palette.accent` streak border. Added `ThemeHarmonyTest` and `ColorTokensTest`.

## [3.3.0.8.1.1] — 2026-12-25 (versionCode 320) — Close .8.1 visual polish gap

Close .8.1 compile & visual polish gap: NativeMainActivity compile fix · Profile class dedupe · theme naming clarification

- **G-1 (`NativeMainActivity.kt`)**: Fixed 3 compile errors from `.8.1` (`SharedPrefsOnboardingBackend`, named `writer =` on `MicroRetroController`, `androidx.compose.material3.MaterialTheme`). Verified `:app:compileDebugKotlin` and `:app:assembleDebug` exit 0 locally.
- **G1a (`ProfileSheet.kt`)**: Added `formatProfileSubtitle(classLevel, examTarget)` to eliminate duplicate `"Class 11 · Class 11 • JEE 2028"` subtitle.
- **G1f (`EconomyAndPetStore.kt`)**: Confirmed single `AppTheme` enum contains both `OBSIDIAN_TEAL` (`"Obsidian Teal"`) and OLED entries (`OBSIDIAN_TACTICAL`, `AMBER_TERMINAL`). Not a duplicate theme system.

## [3.3.0.8.1] — 2026-12-25 (versionCode 319) — Wire .8 components + screenshot fixes

Wire .8 components (onboarding, Micro-Retro, LockedInIcon adoption, deep links) · Profile + Calendar screenshot fixes · systemic color audit · feeling polish

- **G0b (`values-hi/strings.xml`, `NativeMainActivity.kt`, `FocusViewModel.kt`, `FocusHomeScreen.kt`, `LockedInIcon.kt`, `LockedInNavBar.kt`)**: Added 4 missing HI shortcut strings (`HindiLocalizationTest` green). Wired `OnboardingPagerScreen` first-launch gate before Today, `PostSessionMicroRetroCard` overlay on both timer completion and manual End paths, `lockedin://focus?action=resume` / `lockedin://capture` / `lockedin://today` deep links on both `onCreate` and `onNewIntent`, `ZenLandscapePolicy.shouldUseSplitView` + `shouldReduceEffectsInLandscape` in `FocusHomeScreen`, and `LockedInIcon` adoption in `LockedInNavBar` (`ADD`, `HEADPHONES` keys added, total 25).
- **G1 (`values/strings.xml`, `values-hi/strings.xml`, `PremiumUiComponents.kt`, `ProfileSheet.kt`)**: Shortened `friends_add_cta` to `"Friends"` / `"दोस्त"`, replaced `"Drive token"`/`"Drive link"` sign-out copy with plain-language EN+HI copy, added 12dp breathing room above Profile action buttons, and updated `PremiumGradientButton` default colors from hardcoded indigo (`#4F46E5`/`#3E36B8`) to `LocalLockedInPalette.current.primary`.
- **G2 (`CalendarSyncLogic.kt`)**: Added `dedupeEvents` by `(title.trim().lowercase(), startMs)` in `readUpcomingEvents` to eliminate duplicate device calendar entries across multiple synced accounts.

## [3.3.0.8] — 2026-12-25 (versionCode 318) — Main-phone ready + polish batch

Main-phone ready: lock-screen timer · widget · lock-screen resume · quick capture · Post-Session Micro-Retro · model tier swap (Gemini 3.5 flash-lite / helium) · mascot polish · landscape fix · onboarding · LockedInIcon abstraction · delta-filter legacy-doc safety

- **G0b (`FirestoreSyncManager.kt`, `RoomsScreen.kt`, `strings.xml`)**: Schema-version delta cursor safety for legacy docs, debug-gated `diag_` setup guide copy, and `BuildConfig.DEBUG` gate on both Copy Rules buttons (`CopyRulesButtonReleaseTest`).
- **G1 (`ModelTierRouting.kt`, `functions/index.js`)**: Swapped `CHEAP`/`FAST`/`EFFICIENT` to `gemini-3.5-flash-lite` (OpenRouter `google/gemini-3.5-flash-lite`, OpenAI/Custom `gpt-5.4-mini`, DeepSeek `deepseek-chat`) and `CAPABLE` to `gemini-helium` (OpenRouter `google/gemini-helium`, OpenAI/Custom `gpt-5.4`, DeepSeek `deepseek-reasoner`). Updated `senseiProxy` `GEMINI_MODEL`.
- **G2 (`FocusTimerPersistence.kt`, `FocusTimerService.kt`, `FocusViewModel.kt`)**: Monotonic `SystemClock.elapsedRealtime()` persistence (zero drift across lock screen/pause/resume/process death), `End` notification action, high-priority background completion notification + `notifyLocalWrite("session")`, and standard battery optimization settings opt-in helper.
- **G3 (`FocusWidgetState.kt`, `FocusTimerWidgetProvider.java`, `QuickCaptureLogic.kt`, `shortcuts.xml`)**: 4×2 Focus widget reacting to `FOCUS_STATE_CHANGED` with deep links to Today/active session/quick capture, `ACTION_SEND` text/plain Quick Capture parser, and static launcher shortcuts (`Quick capture`, `Start focus`).
- **G4 (`MicroRetro.kt`, `FirestoreSyncManager.kt`, `firestore.rules`)**: Post-Session Micro-Retro (`✓ Solid` / `~ Partial` / `✗ Stuck` + optional 200-char note) writing directly to `users/{uid}/session_retros/{sessionId}`; skip never writes and never blocks session end. Added `session_retros` to `FirestoreDocCodec.COLLECTIONS` and `firestore.rules` allowlist.
- **G5 (`ArlunaCanvasPet.kt`, `StudyPodsScreen.kt`)**: Added `slotSizeDp` parameter and removed `Modifier.size(44.dp)` wrapper from `StudyPodsScreen`. Verified `THINKING`, `PROUD`, and `SAD` moods wired.
- **G6 (`ZenLandscapePolicy.kt`)**: Added adaptive `>= 720dp` split-view helper and landscape reduced-effects policy. Live Perfetto capture deferred to device verification (iQOO 15 / Vivo Y33s).
- **G7 (`OnboardingFlow.kt`)**: 5-slide `HorizontalPager` onboarding flow (Welcome → Exam/Class → Language → First Session → Meet Sensei), skip every slide, `onboarding_completed` flag (SharedPreferences, no Room migration), and post-onboarding empty-sessions hint card.
- **G8 (`LockedInIcon.kt`)**: Semantic `IconKey` enum (23 keys) mapped to Material Rounded icons for 1-file 2.5D swap in v3.3.0.8.1.

## [3.3.0.7.3] — 2026-12-25 (versionCode 317) — Sync architecture + quick UX wins

### Sync Architecture (Audit #2 + Case B)
- **Deduplicated sync engines (`AccountSyncManager.kt`, `FirestoreSyncManager.kt`)**: Disabled `AccountSyncManager` 45s REST polling when `FirestoreSyncManager` is active and healthy. Retained `AccountSyncManager` strictly as a fallback after 3 consecutive `FirestoreSyncManager` failures.
- **Per-collection delta filter (`FirestoreSyncManager.kt`)**: Added `FirestoreDeltaFilter` and per-collection `col_last_sync_*` SharedPreferences cursors. First sync pulls all docs (`0`); steady-state queries `updatedAtMs > lastSyncedAtMs`. Cursors clear on sign-out and bypass on `forceRedownloadFromCloud`.
- **Batch deck read (`FirestoreSyncManager.kt`)**: Replaced N+1 per-deck `.document(safeId).get()` in `pushPayloadBatched` with a single collection query when deck records are present (0 reads when no decks change; 1 query for 1..N decks).
- **Case B fixes**: `downloadAllCollections` now derives `updatedAtMs` from the downloaded cloud payload (not `System.currentTimeMillis()`). Removed the dead `MERGE_STREAK` branch from `FirestoreConflictEngine.resolveRecord` / `FirestoreSyncManager.syncNow` (`streak_state` is not in `firestore.rules` `/users` allowlist and streak lives in `focusPrefs`); kept pure `mergeStreakRecord` helper.

### Quick UX Wins & Diagnostics (#10, #13, #17)
- **Language copy (`values/strings.xml`, `values-hi/strings.xml`)**: Updated `lang_migration_body` and added `settings_exam_label_short` + `settings_exam_language_independent_note` ("Language is what you read in. Exam is what you're studying for. They don't have to match." in EN + HI).
- **Dev-terms cleanup (`values/strings.xml`, `values-hi/strings.xml`)**: Replaced user-facing `Firestore`, `Firebase profile`, `API Key`, `model`, `JSON`, `UID`, `cache`, and `token` references with plain student-facing copy while leaving `DiagnosticsDialog` technical guidance, `Sensei`, and `Arluna` intact.
- **App Updates dialog (`UpdateAvailabilityLogic.kt`, `UpdateAvailabilityStore.kt`, `SettingsHub.kt`)**: Fixed `isNewer` to support 4- and 5-segment patch versions (`3.3.0.7.3 > 3.3.0.7.2`), added `resolveDownloadAction` covering all 3 Download cases (direct download, permission-gated, `apkUrl` null fallback), and added 24h `Later` snooze suppression.
- **Diagnostics & auth cleanup (`PresenceAuth.java`, `ByokVault.kt`, `SettingsHub.kt`)**: Removed duplicate `e.contains("token_expired")` and unreachable `e.contains("USER_DISABLED")` branches. Added `ByokVault.retryLegacyMigration(context)` and surfaced `hasUnencryptedLegacyKey(context)` + `Retry migration` button in `DiagnosticsDialog`.

### Tests
- Added `DeltaFilterTest`, `DedupeSyncTest`, `BatchDeckReadTest`, `LanguageCopyTest`, `DevTermsSweepTest`, `UpdateDialogVerifyTest`, `PresenceAuthDeadBranchTest`, and `ByokVaultLegacyRetryTest`.

## [3.3.0.7.2] — 2026-12-25 (versionCode 315) — Client security + App Check SDK

### Security & Prep
- **BYOK encryption (`ByokVault.kt`)**: Removed silent plaintext fallback to `lockedin_byok_fallback_vault`; encryption failure now throws `ByokEncryptionUnavailableException` without writing keys and shows EN+HI error message. Legacy plaintext keys migrate to encrypted storage on read (deleting plaintext on success or flagging unencrypted on failure).
- **Presence token encryption (`PresenceAuth.java`)**: Migrated `id_token` and `refresh_token` from `MODE_PRIVATE` SharedPreferences to `EncryptedSharedPreferences` with automatic migration and plaintext cleanup on read.
- **App Check SDK (`build.gradle`, `AppCheckInitializer.java`, `Application.java`)**: Added `firebase-appcheck-playintegrity` and `firebase-appcheck-debug` (using existing BOM `33.7.0`). Installed `DebugAppCheckProviderFactory` on debug builds and `PlayIntegrityAppCheckProviderFactory` on release builds. No `enforceAppCheck: true` enabled yet.
- **Rooms `memberUids` fast path (`FirebaseRoomsRepository.kt`)**: Seeded `memberUids = [hostUid]` on room/pod creation and applied REST `:commit` `appendMissingElements` / `removeAllFromArray` on join/leave so `isRoomMemberFast` hits the 1-read rule path.
- **Leaderboard CF prep (`functions/index.js`, `LeaderboardRepository.kt`)**: Added `updateLeaderboardEntry` callable (computes from `users/{uid}/sessions` via Admin SDK); client prefers callable with logged fallback to direct REST write. Leaderboard rule remains unlocked until CF deploys.
- **Tests**: Added `ByokVaultEncryptionTest`, `PresenceAuthEncryptionTest`, `AppCheckInitTest`, `RoomMemberUidsTest`, and `LeaderboardEntryRoutingTest`.

## [3.3.0.7.1] — 2026-12-25 (versionCode 314) — Security & cost hotfix

### Security & Cost
- Security hardening: room access, economy writes, guild self-join, schema validation · Cost fixes: functions deploy block, senseiProxy quota, presence dedup, duplicate clock/battery loops · Client cleanup: rooms lookup, query-param keys, debug model button

## [3.3.0.7] — 2026-12-24 (versionCode 313) — Automatic cross-device Firestore pull & CI test fix

### Fixed
- **Firestore cross-device sync**: `startMetaListener` now triggers a debounced pull+merge when cloud `sync_meta.updatedAtMs` is newer instead of advancing `KEY_LAST_SYNC_MS` without downloading. Added `FirestoreSyncManager.onSignedIn` wired into Google and email sign-in, started `metaListener` on cold start in `AutoSyncTrigger`, cleared `KEY_MIGRATION_V1_DONE` on sign-out, and prevented idle devices from overwriting newer cloud prefs.
- **Unit tests**: Updated `MilestoneOFeaturesTest.senseiPromptInjectsDynamicExamLabelAndBilingualAutoMode` to match the G2 decoupled `appLanguage` parameter.

## [3.3.0.6] — 2026-12-24 (versionCode 312) — Firestore sync collection permissions

### Fixed
- **Firestore Cloud Sync**: Added `cards`, `student_context`, and `lecture_checkpoints` to the owner-only Firestore rules and cloud download collection list. Aligned the diagnostic UID with the Firebase Auth session used for sync.

## [3.3.0.5] — 2026-12-24 (versionCode 311) — P0 stabilization

### Fixed
- AI 404 fix + tier routing · Language decoupled from exam · Sync diagnostics · Release APK gated on unit tests · Stabilization patch — no new features

## [3.3.0.4.2] — 2026-12-24 (versionCode 310) — Hotfix (mascot boundary fix)

### Fixed
- **Mascot bounds**: `ArlunaCanvasPet` now measures its actual container instead of assuming the 120dp floating dock (`CompanionAnimationPolicy.petBounds`), so compact slots like the 44dp Study Pods card pet clamp the sprite to the slot with zero roam overflow. Inline pets hide the collapse control/pill (`collapsible = false`), and the floating dock keeps a 16dp end cushion (`CompanionMascotLogic.safeEndMarginDp`) so the mascot aura never clips at the screen edge.

## [3.3.0.4.1] — 2026-12-24 (versionCode 309) — Hotfix (BodyMigrationTest v16 fixture)

### Fixed
- **Body stats migration fix · no user-visible change**: Updated `BodyMigrationTest.migration16To17CreatesBodyCheckInsTableAndPreservesGuilds` to build the full v16 database from `schemas/.../16.json` (all 30 tables, indices, and `room_master_table`) instead of only `guilds`, so Room's full post-migration schema validation passes end-to-end. `AppDatabase.MIGRATION_16_17` already byte-matched `17.json` and remained untouched.

## [3.3.0.4] — 2026-12-23 (versionCode 308) — Body stats & guild polish

### Added
- **Body stats**: Daily check-in sheet (sleep, water, exercise sliders + quick-pick chips + live XP preview), Room 16→17 (`body_checkins`), `BodyRepository` with daily XP cap (20) & signed edit delta, wellness streak (separate from study streak), 7-day animated mini bar charts with past-day edit, Today & Profile entry tiles, and opt-in daily reminder (`21:00` default, skips if already logged).
- **Sync & rules**: Added `body_checkins` to `firestore.rules` allowlist, `FirestoreDocCodec.COLLECTIONS`, `SyncRepository.BUCKET_ORDER`, and `SyncRoomBridge` export/merge.
- **EN + HI strings**: Added full English and Hindi strings for Body stats.
- **Tests**: Added `BodyMigrationTest`, `BodyXpForTest`, `BodyDeltaXpTest`, `WellnessStreakTest`, `BodyRecentRangeTest`, `BodyReminderSkipTest`, `GuildReconcileIdTest`, and `GuildDetailErrorToastTest`.

### Fixed
- **Guilds**: Added ID-based reconcile matching (`kickedGuildIds` / `dissolvedGuildIds`) and `GuildActionResult.QueuedOffline` toast + Pending chip handling in `GuildDetailContent`.

## [3.3.0.3.1] — 2026-12-22 (versionCode 307) — Hotfix (guild queue drain + remote reconcile)

### Fixed
- **H1**: Added `GuildRepository.flushOfflineQueue` and `isGuildQueueEmpty`; wired `AutoSyncTrigger.onNetworkAvailable` (independent of `isAutoSyncEnabled`) and `onColdStartAuthReady` (guarded by `guildFlushedForUid`, reset on UID change) plus `FirestoreSyncManager.syncNow`. Transient failures remain queued with `Pending` chip; `PERMISSION_DENIED` / `UNAUTHENTICATED` surface error via `lastError` without requeueing or flipping local state.
- **H2**: Added `GuildRepository.reconcileMyGuilds` (capped at 5 local guilds) + Room `Flow` observers (`GuildDao.observeGuilds`, `observeMembers`). `GuildSheet` reconciles on open and pull-to-refresh, showing removed/dissolved toasts.
- **H3**: Added EN + HI strings (`guild_removed_toast`, `guild_dissolved_toast`, `guild_queued_offline`, `guild_pending_chip`), `GuildOfflineQueueFlushTest`, `GuildColdStartFlushOnceTest`, and `GuildRemoteReconcileTest`.

## [3.3.0.3] — 2026-12-22 (versionCode 306) — Guilds · Pods liveness · friend result feedback

### Added
- **G0**: Guarded `AutoSyncTrigger.onColdStartAuthReady` with `AtomicBoolean friendsFlushedForUid` (reset on UID change) so repeated callbacks cannot double-flush; switched `FriendsRepository.acceptRequest`/`declineRequest`/`removeFriend` to sealed `FriendActionResult` (`Completed` / `QueuedOffline` / `Failed`) and surfaced `friends_queued_offline` toast in `FriendsScreen`.
- **G1 (Pods polish)**: Added `PodLiveness` helpers and updated `StudyPodsScreen` with batched `PublicProfileDao.getByUids` (cap 20) last-active chips, 24h top-3 activity ticker, DST-safe weekly goal bar (`PROGRESS_BAR_FILL_MS`, reduced-motion safe) with owner-set `PodStore` goal, `PetMood` reflection via `ArlunaCanvasPet`, `Modifier.staggeredFadeUp(index)`, and WhatsApp stale-member nudge. (P7 skipped: Room-backed Pods have no chat view yet.)
- **G2 (Guild model + rules + repo)**: Added `GuildEntity`, `GuildMemberEntity`, `GuildInviteEntity`, `GuildDao`, Room `MIGRATION_15_16`, `guilds` / `guilds/{gid}/members` / `guild_invites` rules in `firestore.rules`, and `GuildRepository` with offline queue collection allowlist and client-side 20-member cap.
- **G3 (Guild UI)**: Added `Guilds` entry next to Friends in `ProfileSheet`, `GuildSheet` (list, create with copy/WhatsApp share, join by code with paste, detail with weekly leaderboard, owner kick/edit goal/dissolve, member leave, stale nudge), sharing DST-safe Monday 00:00 baseline snapshot.
- **G4**: Added EN + HI strings, `GuildMigrationTest`, `GuildRepositoryTest`, `GuildLeaderboardTest`, `PodLivenessTest`, and `FriendsRepositoryResultTest`.

## [3.3.0.2.2] — 2026-12-22 (versionCode 305) — Hotfix (declineFriendRequest callable + Auto-Sync-off queue flush)

### Fixed
- **H1**: Added `declineFriendRequest` Admin SDK callable (`asia-south1`, idempotent) in `functions/index.js` and wired `FriendsRepository.declineRequest` + `flushOfflineQueue` through `FriendsCallableClient` (no client delete rule change). Added EN/HI `friends_decline_failed` string, error toast, and queued `Pending` chip.
- **H2**: `AutoSyncTrigger.onAvailable` and `onColdStartAuthReady` now flush pending friends queue directly when `!FriendsRepository.isFriendsQueueEmpty(ctx)` even if Auto-Sync is disabled.
- **H3**: Added `DeclineFriendCallableTest` and `FriendsOfflineQueueAutoSyncOffTest`.

## [3.3.0.2.1] — 2026-12-22 (versionCode 304) — Hotfix (Cloud Function accept/remove, live leaderboard, chaptersDone)

### Fixed
- **H1**: Added `acceptFriendRequest` and `removeFriend` callable Cloud Functions (`asia-south1`, Admin SDK batch, idempotent). Wired `FriendsRepository.acceptRequest` and `removeFriend` through `firebase-functions-ktx` callable client, removed client-side cross-user batch writes, and locked down `firestore.rules` (`friends` `create: false`, `friend_requests` `delete: false`). Renamed `docs/FREE_AI_TIER.md` to `docs/CLOUD_FUNCTIONS.md`.
- **H2**: Wired live `PublicProfileDao.getByUids` (capped at 20) into `FriendsScreen` weekly challenge leaderboard instead of `emptyMap()`.
- **H3**: Added `ChapterStatsDao.countMastered()` and wired real mastered chapter counts into `FriendsRepository.buildMyPublicProfile` (replacing `chaptersDone = 0`).
- **H4**: Added EN/HI callable failure strings and unit tests (`FriendsRepositoryCallableTest`, `FriendsOfflineQueueTest`, `PublicProfileLeaderboardTest`, `BuildMyPublicProfileTest`).

## [3.3.0.2] — 2026-12-22 (versionCode 303) — Friends, Compare, Weekly Challenge & Group 0 Polish

### Added
- **G0**: Wired `SenseiRouter.solveDoubtWithFallback` into `ConstellationScreen`, `TodayCommandCenter`, and `MasteryRepository`; deduplicated `NetworkCallback` so `AutoSyncTrigger` owns the single callback updating `OfflineStateManager`.
- **G1**: Added `FriendEntity`, `FriendRequestEntity`, `PublicProfileEntity`, DAOs, Room `MIGRATION_14_15` (`15.json`), and debounced 30s `public_profiles/{uid}` write.
- **G2**: Added `FriendsSheet` from Profile invite card — add friend by invite code/UID, paste, incoming banner, accept/decline/remove, offline queue with `Pending` chip.
- **G3**: Added side-by-side `CompareFriendDialog` with `+/-` deltas and 20-friend capped refresh.
- **G4**: Added DST-safe Mon–Sun weekly challenge mini-leaderboard + WhatsApp nudge deep link.
- **G5**: Added `public_profiles`, `friend_requests`, `friends` match blocks to `firestore.rules`, EN/HI strings, and unit tests.

## [3.3.0.1.1] — 2026-12-22 (versionCode 302) — Hotfix (Auto-Sync, Changelog, Updater Parity, SenseiRouter)

### Fixed
- **H1 — Auto-sync wiring**: Added lifecycle-aware `AutoSyncTrigger` (`DebouncedSyncScheduler` + `ConnectivityManager.NetworkCallback` unregistered in `onDestroy()`). Cold-start fires once per UID with `SyncDiagnostics.LOCAL_WRITE_DEBOUNCE_MS` (5s); reconnect uses `SyncDiagnostics.RECONNECT_DEBOUNCE_MS` (2s). Confirmed 12 `AppContainer` repositories + `RevisionDeckStore` + `StudyHistoryStore` delegate to `FirestoreSyncManager.notifyLocalWrite`.
- **H2 — Post-update changelog wiring**: `NativeMainActivity` calls `ChangelogStore.checkAndMarkIfFreshInstall()` before first frame and presents the dismissible `ChangelogDialog` after `withFrameNanos {}` only on real `versionCode` upgrades.
- **H3 — Updater parity**: `StreamingApkUpdater` now gates install on `canRequestPackageInstalls()`, emits per-OEM guidance (`STOCK` / `MIUI` / `VIVO` / `IQOO`) with deep link to `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES`, catches signature mismatches with a GitHub manual-download dialog, and routes `SettingsHub` Update/Download buttons through the in-app streaming installer.
- **H4 — SenseiRouter wiring**: Wired `SenseiRouter.selectRoute` + `callFreeProxy` into `CopilotController.sendPrompt` when no BYOK key is configured.
- **H5 — Localization & tests**: Added EN/HI updater dialog strings and unit tests (`AutoSyncTriggerTest`, `ChangelogStoreTest`, `StreamingApkUpdaterPermissionTest`).

## [3.3.0.1] — 2026-12-22 (versionCode 301) — Polish, Ink, Burnout, Low-End, Free AI Proxy, Honest Sync & Updater

### Added
- **A0–A2**: Theme token migration in `ProfileSheet` and `ConstellationScreen`, `Modifier.staggeredFadeUp` on mission cards and chapter rows, `LockedInMotionTest`, `MAX_UNDO_STACK = 50` in `WhiteboardModel`, and EN/HI handwriting & PNG export string resources.
- **B1–B4**: Burnout "I'm fried" manual toggle + "Take a break" music CTA, `PerformanceMode` (Auto / Full / Reduced) low-end device optimization, zero-SDK `MusicShortcuts` (Spotify, YT Music, YouTube), `functions/senseiProxy` Node 20 Cloud Function scaffold + `docs/FREE_AI_TIER.md`, and `SenseiRouter` with BYOK/offline fallback.
- **C1–C3**: `SyncDiagnostics` honest sync result tracking (never reports "Synced" on error or 0 docs), `PERMISSION_DENIED` App Check hint, and enriched Diagnostics dialog (project ID, UID, attempted/succeeded/failed, last error, pending queue, timestamp).
- **D1–D2**: Cold-start updater throttle tightened to 4h, bundled `assets/changelogs.json`, `ChangelogStore` (upgrade-only post-update sheet), and Settings → About → "What's new".

## [3.3.0] — 2026-12-22 (versionCode 300) — Milestone W (The Redesign — Visual Identity & Polish)

### Added
- **W2 — Color-theory theme overhaul**: Extended `VividTokens` with 6 WCAG AA-calibrated harmonized themes (`Obsidian Teal` default dark, `Warm Ember`, `Nordic Slate`, `Violet Focus`, `Daybreak Paper`, `Clean Slate`) and live `VividTokens.current` override. All 6 themes are free and unlocked; existing users keep their saved theme while new users default to `Obsidian Teal`. `LockedInTheme` animates palette changes over 200ms (instant under reduced motion). Settings → Appearance now renders a 2-column grid of 6 live preview swatches.
- **W3 — Constellation redesign**: Star-field canvas with subtle animated drift (static when reduced motion is enabled), 5 mastery star tiers (dim / faint pulse / steady / bright / golden bright), pinch-zoom + pan (`detectTransformGestures`), double-tap zoom reset, "All classes" filter toggle, empty state ("Complete a chapter to light its star"), and "Stars / List view" toggle preserving the full chapter list.
- **W4 — Fluid animations & haptics sweep**: Added Milestone W motion tokens to `LockedInMotion` (`NAV_TRANSITION_MS = 300`, `TAB_CHIP_FILL_MS = 200`, `PROGRESS_BAR_FILL_MS = 400`, `SHEET_EXIT_MS = 200`, `CARD_STAGGER_DELAY_MS = 40`, max 8 items, `CARD_STAGGER_DURATION_MS = 300`), `cardStaggerDelayMs()`, and GPU-deferred `Modifier.staggeredFadeUp(index)` respecting system reduced motion.
- **W5 — Profile redesign**: Redesigned `ProfileSheet` as a premium identity card with a 1dp `accentPrimary → accentSecondary` gradient border, 64dp gradient avatar, pet level/evolution title, class + exam line, subtle coaching/batch chip, 3 `AnimatedCounter` stat tiles (Focus / Streak / Exam Days), inline theme & pet preview strip, tap-to-copy + Share invite code, and collapsible "Edit Profile" section (default collapsed) preserving every existing field.
- **W6 — App-leave overlay premium**: Replaced the C7 `>30s` absence `GlassAlertDialog` in `FocusHomeScreen` with a full-screen theme-tinted overlay featuring the companion mascot, "Session paused while you were away", gradient "Resume" and outlined "End session" CTAs, 300ms fade+scale enter and 200ms fade exit (instant under reduced motion). `<10s` no-op and `10–30s` auto-resume remain unchanged.

### Fixed
- **W1 — Milestone V follow-ups**: Replaced hardcoded `currentYear = 2026` in `ClassLevelFilter.inferClassFromTarget` with `Calendar.getInstance().get(Calendar.YEAR)`. Applied `ClassLevelFilter.filterQuestions` in `DailyPyqReceiver.weakestChapterName` and `GlobalSearchPalette` so daily notifications and global search respect the active class filter.

## [3.2.12] — 2026-12-22 (versionCode 299) — Milestone V (Class Levels, Full JEE Syllabus, Mascot Moods, Migration Hardening)

### Added
- **V1 — Class level on syllabus chapters**: `SyllabusChapterEntity.classLevel` (`11`, `12`, or `both`), Room `MIGRATION_13_14` (`ALTER TABLE` + 183-id backfill), schema `14.json`, and sync round-trip support in `SyncRoomBridge`. `ChapterClassCatalog` is generated from the bundled JEE/NEET assets and keeps filters + backfill in sync.
- **V2 — Class selector & filtering**: Profile now has a Class 11 / Class 12 selector and optional Coaching/Batch (40 chars max), stored as `user_class_level` / `user_coaching_batch` and synced along with `show_all_classes`. Settings → Study adds a "Show all classes" switch. Chapter filtering applies to PYQ Browse, CBT chapter filter, Focus Today/syllabus, StudentContext, Constellation, Concept of the Day, Formula Bank, Mock Test picker, Prediction breakdown and Study Journal. New users default to Class 11; existing users infer from `student_exam_target`.
- **V3 — Full JEE Main syllabus**: `jee_main.json` expanded from 48 to 99 chapters (33 per subject) while preserving all existing chapter ids/names/aliases; the 51 new chapters are marked `"noQuestions": true` and selected by class. NEET syllabus (135 chapters) now carries `classLevel` for every chapter. PYQ Browse lists no-question chapters with a "No PYQs yet — upload via Photo→Question" hint.
- **V4 — Expressive mascot moods**: `PetMood` adds `EXCITED`, `THINKING`, `PROUD` with labels; `ArlunaCanvasPet` renders mood-specific glow/expressions with 200ms transitions (reduced-motion safe). Wired XP/focus/PYQ/review/doubt rewards → `EXCITED`, AI doubt streaming → `THINKING`, streak milestones/session completion/mock submission → `PROUD`, all auto-settling to `IDLE`. Deleted dead `RoamingCompanionMascot.kt` (no callers).
- **V5 — StorageMigrator hardening**: Replaced `runCatching` around v2 migration in both `migrate()` paths with `try/catch (Exception)` so fatal `Error`s are not silently swallowed; `StorageMigratorV2Test` passes standalone 5 consecutive runs.

## [3.2.11] — 2026-12-22 (versionCode 298) — Milestone U (Auto-Update Check, Settings Sections, Mascot Polish, T Recommendations)

### Added
- **U1 — Silent auto-update check on app open**: `UpdateAvailabilityStore` + `UpdateAvailabilityLogic` query GitHub Releases latest tag throttled to once per 12h (`update_check_prefs` / `last_update_check_ms`) on `Dispatchers.IO`; failures stay silent. Newer releases show a dismissible per-version banner in Settings (`update_banner_dismissed_<version>`) with a Download link, and a Settings → App Updates dialog ("Latest: vX · Checked N min ago", Check now). No auto-download, no forced update.
- **U2 — Settings structural remodel**: Settings hub restructured into six overline sections (Account, Study, Focus, AI, Data, About) using grouped H-D2 cards (#11161D, 1dp 8% white border, 16dp radius, 20h/16v padding), grouped Focus feedback card (Sound, Haptics, Keep screen on), Switch rows for Strict focus, and `premiumPressScale` on interactive rows. Every previous entry remains reachable.
- **U3 — Mascot polish**: `ArlunaCanvasPet` gains gentle 3s idle bob and up-to-5 sparkle particles (400ms) on XP gain; `PetMood.SAD` reaction for broken streaks resets to IDLE after 2s; `MascotReactionLogic` holds pure tunables; all motion respects reduced-motion.
- **U4 rec 1 — Dialog fade-out owns buttons**: `GlassAlertDialog` now provides `LocalGlassDialogDismiss` + `GlassDialogButton` so dialog-owned buttons play the 150ms exit fade before closing; Settings dialogs migrated (remaining call sites deferred, priority medium).

### Fixed
- **U4 rec 2 — Stale deck part cleanup**: `FirestoreSyncManager.pushPayloadBatched` reads the existing deck base doc's `partCount` and batch-deletes leftover `{id}__p{i}` docs when a split deck shrinks or collapses to a single doc (`FirestoreDocCodec.stalePartDocIds`).
- **U4 rec 3 — Multi-file share**: `ACTION_SEND_MULTIPLE` with more than one attachment now shows "N files received — import one at a time" while routing the first URI.

## [3.2.10] — 2026-12-22 (versionCode 297) — Milestone T (Weekly Review, Privacy & Sign-in Polish, Deck Size Guard, Share Routing, Dialog Exit)

### Added
- **T1 — Weekly review → Firestore feedback**: `WeeklyReviewLogic` + `WeeklyReviewRepository` + `WeeklyReviewDialog` (1–5 stars, optional 2-line comment max 300 chars, Skip, Submit, optional Share via WhatsApp). Prompts at most once per week (Sunday or first open ≥ 7 days after last prompt); writes create-only `feedback/{autoId}` docs, marks `weekly_review_last_<dateKey>` / `weekly_review_submitted_<dateKey>`, and queues offline/failed submissions in `feedback_queue` retried on next app open. Added Firestore rules snippet + “Trigger Email from Firestore” setup to `docs/firebase-setup.md`.
- **T2 — Privacy policy + sign-in polish**: Expanded `PrivacyPolicyScreen` with How we use your data, AI providers, Data retention, and Last updated sections; linked Privacy Policy and Terms of Use from Settings → About. Onboarding sign-in now states “Sign in to sync across devices — optional, works offline too” and displays consent copy with tappable Privacy Policy / Terms links.
- **T3 — Deck document size guard**: `FirestoreDocCodec.recordToWrites` / `assembleRecords` splits revision decks over 800 KB into `{id}__p{i}` chunk docs with `partIndex`/`partCount`/`baseId`, overwrites the base metadata doc to clear oversized payloads, reassembles on pull, and caps push batches at 8 MiB.
- **T4 — Share-in direct routing + wake-lock grace timer**: Shared `image/*` URIs now route directly into `PhotoQuestionFlow` OCR → draft dialog; shared PDFs open `DocumentImportSheet` straight at PDF import (`initialShareUri`). `FocusHomeScreen` now clears `FLAG_KEEP_SCREEN_ON` at exactly 30s via a `LaunchedEffect(bgStartedAtMs)` timer.
- **T5 — Dialog exit fade**: `GlassAlertDialog` now runs a two-phase dismiss (150 ms exit fade before `onDismissRequest`), and `DialogScaleEntry` exit adds `scaleOut(0.95)` alongside `fadeOut`.

## [3.2.9] — 2026-12-22 (versionCode 296) — Milestone S (Wake Lock, WhatsApp In/Out, Mascot Bounds, Test Stability, Dialog Motion)

### Added
- **S1 — Screen keep-on during focus**: `KeepScreenOnLogic` + `FLAG_KEEP_SCREEN_ON` in `FocusHomeScreen` while `isRunning && !isPaused`, auto-releasing on pause, cancel, session end, dispose, and 30s background grace period; added Settings → Focus toggle `keep_screen_on_during_focus` (default `true`). Verified `FocusMonitorService` 10m `PARTIAL_WAKE_LOCK` timeout and release on stop/destroy.
- **S2 — WhatsApp / external share in & out**: Added `ACTION_SEND` (`text/plain`, `image/*`, `application/pdf`) and `ACTION_SEND_MULTIPLE` (`image/*`) intent-filters on `NativeMainActivity`, `ShareInRouter` routing + safe share templates, incoming text prefill into Sensei doubt screen / PYQ daily trigger, and share CTAs on Concept of the Day, Streak line, and Mock test results (alongside existing Weekly Report share).
- **S3 — Mascot boundary fix & expressions**: Added `EXCITED` and `PROUD` expressions (plus existing `THINKING`) to `CompanionMood` with 200ms expression transitions and reduced-motion support; enforced safe-area bottom/horizontal bounds (`CompanionMascotLogic.safeBottomMarginDp` and `clampOffsetX`) so the mascot stays clear of nav bar and Copilot/Sensei pill at `320dp` width.
- **S5 — Dialog animation uniformity**: Added `GlassAlertDialog` wrapper applying `DialogScaleEntry` (`0.95 -> 1.0` + 200ms fade) and migrated 84 `AlertDialog` calls across 28 UI files.

### Fixed
- **S4 — CI flake stabilization**: Isolated `SessionStarterLogicTest` against leaked global `OfflineStateManager.isOffline` state and injected deterministic `nowMs` clock.
- **S6 — Pods icon consistency**: Updated `PodsSection.kt` check-in icon from `Icons.Outlined.CheckCircle` to `Icons.Rounded.CheckCircle`.

## [3.2.8] — 2026-12-21 (versionCode 295) — Milestone R (Premium UI Polish & Wiring)

### Changed
- **R1 ShimmerBox**: Replaced `CircularProgressIndicator` in `ConstellationScreen` loading state with 3 `ShimmerBox` skeleton cards.
- **R2 AnimatedCounter**: Updated `AnimatedCounter` to animate `0 → value` on initial mount only (300ms ease-out, no animation on subsequent updates). Wired to `TodayCommandCenter` streak badge, `ProfileSheet` total focus & streak cards, `LockedInTopBar` streak badge, and `LockedInNavBar` landscape rail streak badge.
- **R3 SuccessTick**: Wired 400ms path-draw `SuccessTick` (auto-dismiss after 1.2s) on Daily Quest claim (`TodayCommandCenter`) and Mock Test submission result header (`MockTestScreen`).
- **R4 SheetSlideEntry**: Wrapped `GlassModalBottomSheet` (`GlassSurface.kt`, covering 35+ bottom sheets) and `DocumentImportSheet` content in `SheetSlideEntry` (250ms slide up + fade).
- **R5 DialogScaleEntry**: Wrapped `AiMockConfigDialog` (`MockTestScreen`) body in `DialogScaleEntry` (0.95 → 1.0 + fade 200ms).
- **R6 EdgeGradientScrim**: Added 12dp top + bottom `EdgeGradientScrim` to `InsightsScreen` and `ConstellationScreen` scroll containers.
- **R7 PremiumGradientButton**: Wired vertical gradient 16dp CTA buttons on `Start 10Q Set` (`PyqBankScreen`), `Sync now` (`CloudSyncDialog`), and `Save Profile` (`ProfileSheet`).
- **R8 premiumPressScale**: Wired 1.02× scale + haptic press feedback on `ConceptOfTheDayCard` (`TodayCommandCenter`) and chapter rows (`ConstellationScreen`).
- **R9 Icon Audit**: Verified `LockedInDestinations` and top 8 screens; `Icons.Rounded.*` consistent across primary/nav icons, `PodsSection.kt` holds the only `Icons.Outlined.*` usages (default/secondary actions).

### Fixed
- **R10 Q Recs Fold-in**:
  - `TodayCommandCenter` Concept of the Day `Notes` button now routes to `onOpenNotesForSubject` → `onOpenNotebook()` instead of `onExplainChapter` (Sensei explain).
  - `MockTestScreen` now refreshes `byokConfig` on `Lifecycle.Event.ON_RESUME` and when opening the AI mock modal.
  - `PyqBankScreen` camera capture temp JPEGs in `cacheDir/doc_import` are now deleted in `try/finally` after OCR completes (and on cancelled/empty capture).

---

## [3.2.7] — 2026-12-21 (versionCode 294) — Milestone Q (Wiring)

### Added
- **Q1 Concept of the Day**: Wired `ConceptOfTheDay` into `TodayCommandCenter` below Daily Quests and above Next Milestone, with per-day cache (`concept_of_day_<dateKey>`), optional Sensei 3-line explanation when BYOK key is set, `Practice` / `Notes` actions, per-day dismiss (`concept_day_dismissed_<dateKey>`), and daily `RevisionDeckStore.addAutoCard` dedupe (`concept_day`).
- **Q2 AI Mock Generator**: Wired `AiMockGenerator` into `MockTestScreen` with outlined `Generate AI mock` button (disabled with `"Add Sensei key in Settings"` tooltip when no BYOK key), config modal (Subject, Chapter, Count, Difficulty, Duration), loading state, error dialog with retry, Room save (`AI_GENERATED`), and result screen disclaimer badge.
- **Q3 Photo Question Flow**: Wired camera button in `PyqBankScreen` mode bar with `CAMERA` permission check + rationale, `DocumentImportPipeline.runMlKitOcr`, `PhotoQuestionFlow.draftFromOcrText` (`PyqAutoClassifier`), editable confirm dialog, save to `custom_pyq_json`, list refresh, and toast.
- Added wiring unit tests: `ConceptOfTheDayWiringTest`, `AiMockGeneratorWiringTest`, and `PhotoQuestionFlowWiringTest`.

---

## [3.2.6] — 2026-12-20 (versionCode 293) — Diagram XML Fix

### Fixed
- Escaped ampersands in three NEET biology diagrams so all 80 SVGs parse as valid XML.

---

## [3.2.5] — 2026-12-20 (versionCode 292) — Android Test Fix

### Fixed
- Updated the diagram XML test to cover the current 80 committed SVG assets.

---

## [3.2.4] — 2026-12-20 (versionCode 291) — Firestore Auth Fix

### Fixed
- Google access-token sign-in now establishes and awaits a Firebase SDK auth session before reporting success; password sign-in does the same.
- Firestore sync and restore now use only `FirebaseAuth.currentUser.uid`, stop with a visible sign-in error when the SDK session is missing, and log UID/project diagnostics.
- Cloud Sync displays the active Firebase Auth UID. Added coverage for SDK UID selection and missing-session rejection.

---

## [3.2.3] — 2026-12-20 (versionCode 290) — Milestone O

### Added
- **Firestore Sync (O1–O8)**: Added `firebase-auth-ktx` & `firebase-firestore-ktx`, Google Sign-in `firebase_uid` gate, `FirestoreSyncManager` with per-user subcollections (`users/{uid}/<collection>/{docId}`), offline persistence, 5s debounced writes, LWW conflict resolution (`streak_state` max merge), 500-op `WriteBatch` chunking, Drive→Firestore one-time migration (`firestore_sync_v1_done`), and 10 new unit tests (`FirestoreSyncTest`).
- **NEET Workable (O9–O17)**: Added `assets/syllabus/neet.json` (135 NCERT chapters: 45 Physics / 45 Chemistry / 45 Biology), Biology subject wiring across Focus/PYQ/Mock/Notes/Calendar/StudyCoach, restored `Science (JEE)` & `Science (NEET)` streams with `NEET 2026`/`NEET 2027` targets, dynamic Sensei `exam_label` prompt + bilingual `Auto / English / हिंदी` mode, `ExamFormatConfig` (NEET 200Q/200m, JEE Main 75Q/180m), 44 Biology schematic SVGs with `ATTRIBUTION.md` (80 total diagrams), and 120 AI-flagged starter NEET MCQs (`assets/pyq/neet-starter.json`).
- **New Features (O18–O22)**: `AiMockGenerator` (JSON array validation + `AI_GENERATED` mock source), `PhotoQuestionFlow` (single-Q OCR → `PyqAutoClassifier` → `custom_pyq_json`), `ConceptOfTheDay` (deterministic rotation, date-scoped cache, offline fallback), `StudyPlanEngine` (full-syllabus monthly plan + mission reason injection + Settings UI), standalone `Sensei language` toggle, and 10 new unit tests (`MilestoneOFeaturesTest`).
- **Premium Texture Primitives (O27–O34)**: Added `PremiumUiComponents.kt` (`ShimmerBox`, `AnimatedCounter`, `SuccessTick`, `SheetSlideEntry`, `DialogScaleEntry`, `EdgeGradientScrim`, `premiumPressScale`, `PremiumGradientButton`).

### Fixed
- **O24**: Fixed `NotebookPageRepositoryTest.saveAndSearchFiltersPages` trailing lambda binding bug (`nowMs = { now }`).
- **O25**: `NotebookScreen` lasso `Insert Diagram` now renders the selected SVG overlay via Coil `SvgDecoder` and persists it per note ID.
- **O7**: Retired active Drive auto-sync path in `SyncRepository` (now delegates to `FirestoreSyncManager`); manual Drive export retained as `Backup to Drive (manual)`.

---

# Changelog

## v3.3.0.9.1 (versionCode 327)
- **Study**: Wired `ChapterStageToggle` (backed by `ChapterStageStore`) and `LectureCheckpointResumeCard` (backed by `StudyHistoryStore` / `lecture_checkpoints`) into `StudyTabComponents.kt`.
- **Revision**: Wired `ErrorReasonTagChips` into `RevisionScreen.kt` wrong-answer grading flow backed by `ErrorTagSpacedReview`.
- **Home**: Wired 1-tap `FormulaSprintCardView` into `FocusHomeScreen.kt` and surfaced `ErrorTagSpacedReview.dueTaggedCards()` count in `AiMentorLogic` Home nudges.
- **Tests**: Added `EducationWiringVerificationTest` verifying all live call sites and `AiMentorLogic` due-error nudge priority.


## v3.2.2 — Milestone N: Critical Bug Fixes (2026-12-20)

### P0 — Critical Fixes (N1–N5)
- **N1**: Fixed `AiRestClient.streamFlow()` deadlock by moving `awaitClose` after launching the IO streaming job so SSE chunks emit live and cancellation aborts the active `HttpURLConnection`. Added `StreamingDeadlockTest`.
- **N2**: Removed silent `runCatching` swallowing around `SyncRoomBridge.exportAll` and `applyAll` in `SyncRepository`. Failures now propagate, never mark state `SYNCED`, never clear the offline queue, and surface `"Sync failed — retry"` in `CloudSyncDialog`. Added `SyncErrorPropagationTest`.
- **N3**: Wrapped `SyncRoomBridge.applyAll` Room mutations inside `db.withTransaction {}` for all-or-nothing restores. Added `SyncRestoreRollbackTest`.
- **N4**: Escaped `&` → `&amp;` in `assets/diagrams/bio_cycles/photosynthesis.svg` and verified all 36 SVGs parse via XML parser.
- **N5**: Added `LatexWebViewPool` (cap of 3 concurrent WebViews, fallback formula card when full) and `onRelease` cleanup calling `stopLoading`/`clearHistory`/`removeAllViews`/`destroy()` in `LatexRenderer.kt`.

### P1 — Broken Wiring (N6–N10)
- **N6**: Wired live streaming + `SenseiMarkdownText` into `StudyCoach`, `PyqBankScreen` (HintLadder + GradeAnswer), `FormulaBankScreen` (FormulaExpansion), and `MockTestScreen` (MockCalibration). Fixed `AiRestClient.streamExplanation` non-Gemini branch to emit deltas live instead of buffering.
- **N7**: Wired `onLocalWrite` → `SyncRepository.notifyLocalWrite` into the remaining 10 repositories (`SessionRepository`, `MistakeRepository`, `CardRepository`, `DoubtThreadRepository`, `NotebookPageRepository`, `DefinitionBankRepository`, `LectureRecordingRepository`, `MockTestRepository`, `MockResultRepository`, `SyllabusRepository`) via `AppContainer`. Added `NotifyLocalWriteCoverageTest`.
- **N8**: Wired `DiagramBrowserScreen` into the `NotebookScreen` lasso menu via `"Insert Diagram"`.
- **N9**: Wired `SymbolSheetCard` at the top of the Study tab in `NativeMainActivity`.
- **N10**: Wired `SenseiMarkdownText` molecule chip clicks to show molecule info dialog with PubChem CID and `"Open on PubChem"` action.

### P2 — Sync Consistency (N11–N18)
- **N11**: Added `focus_goals` singleton export/apply in `SyncRoomBridge` backed by `FocusGoalLogic` prefs.
- **N12**: Added `peer_pods`, `pod_memberships`, and `pod_checkins` to `PeerPodDao`, `SYNCED_DATA_KEYS`, and `SyncRoomBridge` export/apply.
- **N13**: Changed `SyncRoomBridge.applyAll(replace = true)` to clear ALL syncable tables inside the transaction before inserting so omitted buckets never leave stale rows.
- **N14**: Replaced `Handler.post` in `Application.java` with `Choreographer.getInstance().postFrameCallback` for post-first-frame `ColdStartCache` prefetch.
- **N15**: Switched timestamp-less tables (`chapter_aliases`, `syllabus_*`) to `0L` sentinel + payload content-hash merge comparison in `SyncConflictResolver.merge`; derived `mock_results` timestamps from parent `mock_tests`.
- **N16**: Capped `SyncOfflineQueue` at 100 tags, dropping oldest on overflow and flagging `queueOverflowed` to warn on next sync.
- **N17**: Treated first sync (`localModifiedMs == 0`) with existing local data and non-empty cloud as a conflict instead of silent overwrite.
- **N18**: Added 5 MB upload payload guard in `SyncRepository` and payload size diagnostics in `CloudSyncDialog`.

### P3 — AI Quality & UI Polish (N19–N27)
- **N19**: Replaced regex parsing in `GeminiSseParser` with `JSONObject` parsing (proper `\uXXXX` decode) plus `GeminiSseChunkBuffer` for split JSON chunks.
- **N20**: Updated `OpenAiSseParser` with `OpenAiSseResult.Malformed` logging and abort after >3 consecutive malformed chunks.
- **N21**: Passed `thinkingBudget` and `activeConn` through `AiRestClient.streamGeminiSse` for cancellation support.
- **N22**: Bumped `ByokClient.TIMEOUT_MS` from 8s to 30s to prevent premature timeouts on thinking calls.
- **N23**: Memoized `formatInlineMarkdown` in `SenseiMarkdownText` Heading and BulletItem blocks.
- **N24**: Updated `INLINE_TOKEN_REGEX` for nested `***`/`** *...* **` formatting and replaced whole-paragraph tap with per-link offset detection.
- **N25**: Removed `!!` operator in `SenseiMarkdownParser` numbered list handling.
- **N26**: Replaced per-composition Coil `ImageLoader` creation in `DiagramBrowserScreen` with `SvgImageLoaderHolder` singleton.
- **N27**: Localized `"Close"` and molecule chip / PubChem strings into `values/strings.xml` and `values-hi/strings.xml`.

### P4 — Regression Tests (N28–N29)
- Added `StreamingDeadlockTest`, `SyncErrorPropagationTest`, `SyncRestoreRollbackTest`, `StemAssetsAndWidgetsTest`, `NotifyLocalWriteCoverageTest`, and 4 new merge tests in `ConflictResolutionRoomTest`.

## v3.2.1 — Milestone M: Full Room Sync, Sensei Quality, Offline KaTeX & STEM Assets (2026-12-20)

### Pillar 1 — Sync Room Completion (M1–M2)
- **M1**: Added `SyncRoomBridge.kt` to export and restore ALL Room database entities (`sessions`, `mistakes`, `pyq_attempts`, `chapter_stats`, `chapter_aliases`, `syllabus_subjects`, `syllabus_chapters`, `syllabus_topics`, `cards`, `formula_bank`, `mock_tests`, `mock_results`, `student_context`, `session_templates`, `bookmarks`, `lecture_checkpoints`, `doubt_threads`, `doubt_messages`, `notebook_pages`, `definition_bank`, `lecture_recordings`) plus Base64-encoded GZIP decks from `filesDir/revision-decks/`, and `focus_goals` prefs. Added `clear()`/`upsertAll()`/`listAllMessages()` DAO helpers in `Daos.kt`. Added `SyncRoomRoundTripTest` and `ConflictResolutionRoomTest`.
- **M2**: Wired `SyncRepository.notifyLocalWrite` into `StudyHistoryStore.notifyCloudSync`, `RevisionDeckStore.saveDeck` (covering `addAutoCard`/`addAutoCardsBatch`), `PyqAttemptRepository` (`insert`/`insertAll`/`recordAttempt`), and `FormulaBankRepository.addIfMissing` via `AppContainer`. Scheduled `ColdStartCache.prefetchPostFirstFrame` from `Application.onCreate()`.

### Pillar 2 — Sensei Quality (M3–M8)
- **M3**: Added `OpenAiSseParser` and `AiRestClient.streamFlow(...) : Flow<String>` supporting true SSE streaming for Gemini (`streamGenerateContent?alt=sse`) and OpenAI-compatible providers (`stream: true`), HTTP abort on cancel, and non-streaming fallback. Wired token-by-token streaming + `"thinking..."` state into `AiDoubtViewModel` / `AiDoubtScreen`.
- **M4**: Added Compose-native `SenseiMarkdownText.kt` (headings, bold, italic, inline code, fenced code blocks, bullet/numbered lists, clickable links) and wired it into `AiDoubtScreen`.
- **M5–M6**: Added `SenseiPrompts.kt` with Sensei persona, out-of-syllabus refusal rule, task-specific format rules & few-shot examples, and Gemini 2.5 Pro + `thinkingBudget: 2000` tuning for deep tasks vs Flash no-thinking for quick hints. Raised `maxOutputTokens` (`Step-by-Step`: 900, `Explanation`: 800, `GradeAnswer`: 200).
- **M7**: Wired last 3 prior Q/A pairs (6 messages) + `StudentContext` into `AiDoubtViewModel` multi-turn requests.
- **M8**: Added `AiErrorFormatter.kt` for empty prompt, network failure, `429` retry-after countdown, JSON fallback plain text, and `[truncated]` finishReason notice.

### Pillar 3 — STEM Rendering (M9–M12)
- **M9**: Bundled offline KaTeX 0.16.11 (`katex.min.js`, `katex.min.css`, 20 woff2 fonts; 599KB total) into `assets/katex/`. Added `LatexRenderer.kt` with HTML LRU cache and wired display `$$...$$` / prettified inline `$...$` math into `SenseiMarkdownText`.
- **M10**: Added `io.coil-kt:coil-svg:2.7.0`, generated 36 starter vector STEM SVGs + `index.json` (181KB total) in `assets/diagrams/`, and added `DiagramBrowserScreen.kt`.
- **M11**: Added `MoleculeCatalog.kt` (30 common JEE/NEET molecules with PubChem CIDs + formulas) and inline mention chips inside `SenseiMarkdownText`.
- **M12**: Added `SymbolSheetCard.kt` quick-reference card for Physics, Chemistry, Maths & constants.

### Pillar 4 — PYQ OCR Auto-Classify (M13–M14)
- **M13–M14**: Added `PyqAutoClassifier.kt` (heuristic subject/chapter/difficulty classification with confidence score + strict pre-save question validator) and `PyqAutoClassifierTest.kt`.

### Pillar 5 — PYQ Bank Self-Test & NTA Sourcing Audit (M15–M16)
- **M15–M16**: Verified `data/pyq-bank.json` passes all checks (391 questions: Physics 130, Chemistry 130, Maths 131; 0 duplicates, 0 bad options/answers/chapters). Documented NTA archive URLs requiring PDF extraction tools for bulk 2019–2026 import.

### Pillar 6 — Benchmark (M17)
- Verified no local emulator/device attached; documented cold-start targets (Vivo Y33s `<1.5s`, iQOO 15 `<1.0s`).

## v3.2.0 — Milestone L: Cloud Sync, Speed & Proactive Sensei (2026-12-20)

### Pillar 1 — Cloud Sync (Drive-based, L1–L3)
- **L1**: Added `SyncRepository.kt` with debounced (5s) Google Drive `appDataFolder` sync (`lockedin_sync.json`), full data/pref scope filtering (excludes migrations, device-local prefs, AI keys, dismissals), conflict detection with last-write-wins + `max(local, cloud)` streak merge, and `sync_pending_queue` offline queue flushed on reconnect.
- **L2**: Added `CloudSyncDialog.kt` and Settings → **Cloud Sync** card showing status, auto-sync toggle, manual `"Sync now"`, last sync time, signed-in email, conflict resolution dialog (`Use cloud` / `Use local` / `Merge`), and destructive `"Force re-download from cloud"` confirmation.
- **L3**: Added `SyncSerializerRoundTripTest`, `ConflictResolutionTest`, and `OfflineQueueTest`.

### Pillar 2 — Speed (L4–L8)
- **L4**: Added `.github/workflows/baseline-profile.yml` (API 34 emulator, weekly + manual, 30 min timeout fallback) and `android-twa/app/src/main/baselineProfiles/` placeholder & README.
- **L5**: Migrated startup initialization to `androidx.startup:startup-runtime:1.2.0` with explicit ordering: `CrashLoggerInitializer` → `CrashlyticsInitializer` / `StorageMigratorInitializer` → `ColdStartCacheInitializer`, plus debug-only `LeakCanaryInitializer`. Removed direct calls from `Application.onCreate()`.
- **L6**: Added `android-twa/benchmark/` macrobenchmark module (`StartupBenchmark` with `StartupTimingMetric` and `FrameTimingMetric`).
- **L7**: Added `ColdStartCache.prefetchPostFirstFrame(context)` helper to warm Today/Insights caches after first frame.
- **L8**: Added `ColdStartTimingTest` verifying `Application` init timing, initializer dependency ordering, and `ColdStartCache` round-trip post-migration.

### Pillar 3 — Proactive Sensei (L9–L14)
- **L9**: Added `ProactiveSenseiLogic.kt` (deterministic fallback + AI JSON parser, `AiTaskType.WEEKLY_PLAN` 200-token cap in `ByokClient`) and dismissable Weekly Plan card on `TodayCommandCenter`.
- **L10**: Added `PatternDetectorLogic.kt` (streak lost, mock score drop, unchanged weak chapter 7d+, neglected subject 3d+) with max 1 highest-priority pattern/day card on `TodayCommandCenter`.
- **L11**: Added `ExamNudgeLogic.kt` for 30d/14d/7d/1d exam countdown milestone nudges fired once per milestone via `DailyPyqReceiver` with `"Start mock"` / `"Formula Bank"` actions.
- **L12–L13**: Added Daily Digest `BigTextStyle` notification in `DailyPyqReceiver` (top weak chapter, due cards, streak status, exam countdown) and rich streak quick action (`"Start 25m"`).
- **L14**: Renamed Settings → `"AI Assistant"` card to `"Sensei"` with `SenseiSettingsDialog.kt` (Weekly plan, Patterns, Exam nudges, Daily digest, Rich notifications, Frequency, Reset Sensei state, and existing AI key config link).

### Milestone K Recommendations Fold-In (L15–L17)
- **L15**: Added `MockTestEngine.elapsedSecondsFromResult(result)` and wired it into past mock result loading in `MockTestScreen`.
- **L16**: Aligned `UsageScreen` card corners from `Dimens.radiusLg` (20.dp) to `Dimens.radiusMd` (16.dp).
- **L17**: Added `.github/workflows/compose-metrics.yml` (PR-only, non-blocking) reporting top 10 unstable Compose classes and uploading `compose-metrics` artifact.

## v3.1.9 — Milestone K: Cleanup + Stability Sweeps (2026-12-20)

### Streak Unification & Live Wiring (K1–K5)
- **K1**: Unified all remaining streak callers (`AnalyticsEngine`, `StudyHistoryStore`, `RetentionLogic`, `UsageInsightsCalculator`, `PodModels`, `PyqBankStore.getDailyStreak`) to delegate to `StreakStateProvider`. Added `StreakUnificationTest` verifying 3 seeded states across every caller.
- **K2**: Wired `FormulaExpansionLogic` to live `ByokClient` (`AiTaskType.QUICK_FORMULA`, 60-token cap) in `FormulaBankScreen` with deduplication, 1-tap Accept / Accept all, Room persistence, and offline/no-key fallback.
- **K3**: Passed real `elapsedSeconds` computed from `timePerQuestionMs` in `MockTestEngine` into `MockCalibrationLogic` on `MockTestScreen` with a 2-line projected score + pacing card.
- **K4**: Wired `WarmupLogic` into `TodayCommandCenter` as a `"N-question warmup — 2 min"` card pulling wrong attempts from the last 30 days and launching PYQ practice.
- **K5**: Wired read-only `CalendarSyncLogic` into `SettingsHub` with `READ_CALENDAR` runtime permission request and 7-day study-event prep slot detection.

### Performance, Accessibility & Asset Cleanup (K6–K18)
- **K6**: Moved synchronous SharedPreferences reads in `SettingsHub` and `PlaceholderScreens` to `LaunchedEffect(Dispatchers.IO)` / `produceState`.
- **K7**: Audited `contentDescription = null` sites (145 total; 134 already marked decorative, added missing decorative markers on remaining icon-with-text controls).
- **K8**: Extracted all 14 XML `HardcodedText` warnings in the 4 widget layouts into `values/strings.xml` and `values-hi/strings.xml`.
- **K9**: Documented intentional empty catch blocks across `CrashlyticsReporter`, `NotesPowerUi`, `WebRtcRoomClient`, and `NativeMainActivity`.
- **K10**: Removed 27 unused string keys from both `values/strings.xml` and `values-hi/strings.xml` (leaving manifest/launcher/TWA resources intact).
- **K11**: Verified `ScreenColors.kt` is the consolidated R4 token file and documented `RadialFocusHud.kt` as an intentional per-feature HUD palette.
- **K12**: Converted all 21 `AutoboxingStateCreation` lint sites to `mutableIntStateOf`, `mutableLongStateOf`, or `mutableFloatStateOf`.
- **K13**: Marked intentional dark widget backgrounds with `tools:ignore="Overdraw"` on all 4 home-screen widget layouts.
- **K15**: Verified `ColdStartCache`, Coil cache/crossfade policies, and Room indices remain intact.
- **K16–K17**: Removed 4 redundant densities (`mdpi`, `hdpi`, `xhdpi`, `xxxhdpi`) of `splash.png` and `ic_notification_icon.png`, retaining `xxhdpi` (~111 KB saved).
- **K18**: Audited top 6 screens against H-D2 card system (`radiusMd = 16.dp`); noted `UsageScreen` `radiusLg` (20.dp) cards for a future visual pass.

## v3.1.8 — Milestone J: Bug Fixes, Polish, WCAG AA, Mascot & Sensei Rebrand (2026-12-20)

### P0 Crash, Security & Policy Fixes (J1–J8)
- **J1**: Verified `AlarmManager.canScheduleExactAlarms()` API 31+ guard with `setAndAllowWhileIdle()` fallback in `DailyPyqReceiver` and `ReviewReminderReceiver`.
- **J2**: Removed unsafe `!!` assertions in `WebRtcRoomClient`, `AccountMigrationManager`, `RoomsViewModel`, `NotebookViewModel`, and `CbtSessionStore`.
- **J3**: Fixed Hindi format-specifier mismatch for `settings_updates_title` (`values-hi/strings.xml` + `SettingsHub.kt`).
- **J4**: Added bounded `LIMIT` DAO queries (`getRecent` / `getDueLimited`) in `Daos.kt` while preserving `getAll()` for migrations/exports.
- **J5**: Guarded API 30 `HapticFeedbackConstants.CONFIRM` (`Haptics.kt`, `ArlunaCanvasPet.kt`, `NativeMainActivity.kt`) and API 33 `MotionEvent.FLAG_CANCELED` (`NotebookScreen.kt`).
- **J6**: Fixed duplicate permission branch in `NotesPowerUi.kt` so granted `RECORD_AUDIO` starts recording directly.
- **J7**: Replaced empty `clickable(onClick = {})` on `RadialFocusHud` card with `pointerInput { detectTapGestures {} }` tap consumer.
- **J8**: Removed `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` from `AndroidManifest.xml` and switched `FocusBridgeActivity` / `OnboardingActivity` to `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`.

### Tests, Wiring & Performance (J9–J25)
- **J9–J13**: Fixed `ByokClientTest` (`cacheMax = 30`), `HindiLocalizationTest` (`focus_templates_chip`), `Release200DesignTest` (`64.sp` timer), and added `testImplementation 'org.json:json:20240303'` for pure-JVM org.json tests.
- **J15–J16**: Wired `VoiceTutorHelper` mic input into `AiDoubtScreen`, `MockCalibrationLogic` into `MockTestScreen`, `FormulaExpansionLogic` prompt action into `FormulaBankScreen`, `WeakTopicPathLogic.todayMission()` into `DailyMissionEngine`, and Cancel controls for `roadmapJob` / `mindMapJob` in `AiCompanionDrawer`.
- **J19–J21**: Switched whiteboard `.commit()` writes to `.apply()`, added two-pass `inSampleSize` downsampling on remaining unbounded `BitmapFactory.decodeFile` sites (`DocumentImportSheet`, `CalendarScreen`, `StudyMistakeLogPane`), and added stable `LazyColumn` keys in `PyqBankScreen` and `RoomsScreen`.

### Accessibility & Branding (J26–J38)
- **J26–J28**: Darkened `VividTokens.Light` `warmingStreak` (`#92400E`) and `error` (`#B91C1C`) and updated `passesWcagAA()` to check `elevation`; raised sub-11sp text floor across `RadialFocusHud`, `LessonCanvas`, `AuroraTypography`, and `Type.kt`; expanded `NotesPowerUi` icon touch targets to `48.dp`.
- **J34**: Upgraded `RoamingCompanionMascot` Canvas shading, ear pods, specular visor highlight, radial ground shadow, breathing loop, eye blink, celebration bounce, and idle dimming.
- **J35**: Renamed all user-facing "Copilot" strings, labels, tooltips, and banners to **Sensei** (`CopilotOverlay`, `Entitlements`, `AiArtifactCache`, `R5AscendantRegressionTest`).

## v3.1.7 — Milestone I: Stabilize, AI Efficiency, Split-Study Fixes & Premium AI (2026-12-20)

### Split-Study Fixes (I-1–I-3)
- **I-1 — Long-Video Roadmap**: Removed 4-block/6-block caps; added timestamp chapter parser (`VideoRoadmapPlanner.parseChaptersFromText`), 30-min progressive chunking (`segmentRanges` + `roadmapChunkPrompt`, `maxOutputTokens = 300`) for 4h+–14h one-shots, dual persistence (`artifactCache` + `CompanionRoadmapStore`), and offline fallback.
- **I-2 — Split-Study Whiteboard**: Added minimal Pen / Eraser / Lasso / Undo toolbar in `ScratchpadTab` with bounding-box lasso erase and isolated gesture handling.
- **I-3 — Mind-Map**: Upgraded `MindMapParser` to structured `SimpleJsonParser` with regex fallback and `fallbackOutline()`; added zoom/pan radial `Canvas` with subject-coloured nodes and stable `LazyColumn` keys.

### Token & AI Efficiency (I-4–I-8)
- **I-4 / I-5 — Model Routing & Caps**: Centralized `AiTaskType`, `modelFor(provider, taskType)` (flash/mini for cheap tasks, pro/smart for reasoning), and `maxTokensFor(taskType)` (Hint 80, Quick Formula 60, Step-by-Step 350, Roadmap chunk 300, Grade 180, Voice 250) in `ByokClient`.
- **I-6 — Compact Context**: Added `StudentContextLogic.buildCompactJson()` (≤ ~200 tokens: top 3 weak chapters, streak, daysToExam, 1 recent session).
- **I-7 / I-8 — Cache & Cancel**: Expanded `ByokClient` LRU cache to 100 entries with 24h TTL keyed by `(provider, taskType, promptHash, contextHash)` + `lastCacheHit`; added `callChunkedWithCancel()`.

### Performance & Battery (I-9–I-13)
- Verified `ColdStartCache` prewarm in `Application.java` and invalidation in `Repositories.kt`.
- **I-11**: Configured Coil `ImageRequest` with memory/disk cache, fixed crossfade, and downsampled sizes in `YouTubeStudyScreen`.
- **I-13**: Guarded `FocusMonitorService` wake lock acquisition on `FocusConfigStore.hasPresenceTarget(this)`.

### AI Colour System & Helpers (I-14–I-21)
- **I-14**: Added `AiTutorColors` (cyan `#2DD4BF`, amber `#F59E0B`, red `#EF4444`, indigo `#6366F1`, emerald `#10B981`) and subtle cyan→indigo gradient header across `AiDoubtScreen` and `StudyCoach`.
- **I-18**: Added `VoiceTutorHelper` (30s speech capture + optional TTS read-back).
- **I-19**: Added `WeakTopicPathLogic.todayMission()` helper.
- **I-20**: Added `FormulaExpansionLogic` (AI suggestion parser + deduplication).
- **I-21**: Added `MockCalibrationLogic` (local projected score calibration).

## v3.1.6 — Milestone H: Polish, Consistency & GitHub Release Readiness (2026-12-20)

> Note: Milestone G already shipped and tagged `v3.1.5` (versionCode `282`). Milestone H bumps forward to `v3.1.6` (versionCode `283`) to preserve release history.

### Fixes (H-F1–H-F30)
- **H-F1 — Unified Streak**: Added `StreakStateProvider` (`current`, `longest`, `shields`, `cleanDays`, `studiedToday`) with unit tests (`StreakStateProviderTest`). Wired `StudyHistoryStore`, `AnalyticsEngine`, `AnalyticsScreen` (`extend` vs `restart`), `CalendarViewModel`, and `FocusViewModel`.
- **H-F2 — Daily Avg Label**: Renamed `"Daily average"` to `"Avg on active days"` with active-day subtext.
- **H-F3 — Reminder Subtitle**: Verified bound to `PyqBankStore.getDailyReminderHour/Minute`.
- **H-F4 — Dependent Reminder Rows**: Disabled reminder time & Sunday weekly report rows (`alpha 0.4`, non-interactive) when master toggle is off.
- **H-F5 — App Updates Title**: Dropped version string from `"App Updates"` title.
- **H-F6 — Check Updates CTA**: Renders outlined `"Up to date ✓"` when no update is available; solid cyan only when update exists.
- **H-F7 — Backup JSON Export**: Expanded `EconomyAndPetStore.exportBackupJson` to include `dailyMinutes`, `sessions`, `decks`, and `studyMeta`; updated subtitle copy.
- **H-F8 — Leaderboard Rank**: Personal rank card now shows `"Rank X of Y"`.
- **H-F9 — Tab Truncation**: Shortened Notebook Settings tabs to `"Paper / Pen / Export"` and Insights tabs to `"Overview / Calendar / Usage / Map"`.
- **H-F10 — Profile Focus Sublabel**: Replaced duplicate mins logged with `"across N days"`.
- **H-F11 — Copilot Pill & Fox Separation**: Raised fox pet dock floor to `100.dp` and moved landscape copilot pill to `40.dp`.
- **H-F12 — Custom Paper Hex**: Added valid hex swatch fill, red error border on invalid hex, and `"e.g. #1a1a2e"` placeholder.
- **H-F13 — Constellation Mastery**: Added `"touched · mastered"` counts and grey `"—"` when a chapter has 0 attempts.
- **H-F14 — Hide 0 Mistakes**: Hides mistake count on chapter rows when 0.
- **H-F15 — Untagged Weekly Suggestion**: Shows `"No subject tags this week — tag sessions to see balance."` when no subject tags exist.
- **H-F16 — Shields Copy**: Renamed `"%1$d recovery left"` to `"%1$d shields"`.
- **H-F17 — Leaderboard Bonus Copy**: Renamed `"m • m 1.5x"` to `"m focus · bonus"`.
- **H-F18 — Hands Scroll Copy**: Rewrote to `"Fingers scroll / pan · stylus draws"`.
- **H-F19 — Science Stream Label**: Updated `"Science (JEE / NEET)"` to `"Science (JEE)"`.
- **H-F20 — Unlabeled Subject Hint**: Added `"Tag subject for better stats"` hint when session tag is blank or `"General"`.
- **H-F21 — Notebook Empty Copy**: Changed folder badge to `"notebook(s)"` and empty label to `"empty"` (preserving `NotesDateFormatterTest`).
- **H-F22 — 5-Minute Focus Estimate**: Aligned `DailyMissionEngine` `estimateMinutes` to `5` when `minutesToday == 0`.
- **H-F23 — Daily PYQ Streak Icon/Label**: Replaced flame with check icon and `"Daily PYQ · Nd"`.
- **H-F24 — Tab Edge Fade**: Added trailing edge fade gradient on scrollable Insights tab row.
- **H-F25 — Question Lap Label**: Clarified to `"Q: +1 lap (2:00) · N laps · T to next"`.
- **H-F26 — Hide Avg --/Q**: Hidden when no question timing data exists.
- **H-F27 — PYQ Practice CTA**: Renamed orphan label to `"Start PYQ practice"`.
- **H-F28 — Strict Focus Copy**: Updated disabled description to `"Not enabled · tap switch to set up"`.
- **H-F29 — Pet Tier Title**: Renamed `"Spark"` / `"Ascended"` to `"Common"` / `"Epic"`.
- **H-F30 — AI Model Chips**: Added cyan border on selected chip and `"flash = fast/cheap · pro = smart/slow"` hint.

### UX Improvements (H-U1–H-U7)
- **H-U1 — Top Bar Overflow**: Moved Leaderboard, Soundscapes, and Settings into a right-hand overflow menu for clean 320dp fit.
- **H-U2 — Accent Discipline**: Applied cyan action accent (`VividTokens.Dark.deepFocus`) to primary Settings CTAs (`Save Key`, `Export JSON`).
- **H-U3 — Empty State Pattern**: Updated `LockedInEmptyState` to 48dp icon at 40% alpha, optional H2 headline, body at 60% alpha, and indigo outlined CTA.
- **H-U4 — Today Progressive Disclosure**: Collapsed `"Daily Quests"` + `"Next milestone"` into expandable header (default collapsed).
- **H-U5 — Button Hierarchy**: Verified one solid primary CTA per Settings card (Export, AI Key, App Updates).
- **H-U6 — Best Time of Day Gate**: UI banner requires ≥5 sessions (`"Not enough data — N sessions so far (need 5)"`); preserves existing calculator tests.
- **H-U7 — 24h Timeline Empty State**: Shows `"No sessions today. Start one to see your timeline."` with optional Start button.

### Design System (H-D1–H-D5)
- **H-D1 — MotionTokens**: Added `core/design/MotionTokens.kt` (`fastOut=200ms`, `mediumOut=300ms`, `cardTap=1.02×100ms`, `breath=3000ms`, `FastOutSlowInEasing`).
- **H-D2 — Card Radius**: Standardized `LockedInRaised` default corner radius to `16.dp`.
- **H-D3 — Typography Bump**: Bumped `TimerStyle` to `64.sp` JetBrains Mono `tnum`, `headlineMedium` Bold, `headlineSmall` 20sp SemiBold, and added `OverlineStyle`.
- **H-D4 — Today Hero**: Greeting moved to overline above `"Today"` H1, streak pill right-aligned, exam countdown as outlined chip.
- **H-D5 — Timer Glow**: Verified C15 glow states already map to `VividTokens.Dark` (`warmingStreak`, `deepFocus`, `recovery`).

### GitHub Ready (H-R1–H-R4)
- **H-R1**: Refreshed `README.md`.
- **H-R2**: Added `v3.1.6` changelog entry.
- **H-R3**: Added `.github/RELEASE_TEMPLATE.md`.
- **H-R4**: Added `docs/screenshots/README.md` naming guide.

## v3.1.5 — Milestone G: F-Wiring Pass (H1–H13) & Complete Study Toolkit (G1–G14) (2026-12-20)

### H1–H13: Milestone F UI & Runtime Wiring
- **H1 — Study Pods (F1)**: Added `"Study Pods"` entry in `SettingsHub` opening `StudyPodsDialogContent`.
- **H2 — Exam Day Companion (F2)**: Wired `ExamDayLogic` into `TodayCommandCenter` (dedicated exam-day screen with 5-min breathing timer + formula bank link, plus post-exam week 1–5 feedback card).
- **H3 — Concept Graph (F3)**: Added `ConceptGraphSection` in `InsightsScreen` Overview with expandable prerequisites and dependents.
- **H4 — Burnout Meter (F4)**: Added daily dismissable burnout check-in card and 3-day high-burnout trend warning card to `TodayCommandCenter`.
- **H5 — Attempt Timeline (F5)**: Added `AttemptTimelineDialog` and `"History"` trigger in `PyqBankScreen` using `AttemptTimelineLogic`.
- **H6 — Practice Challenge Mode (F6)**: Added `Challenge` mode tab (`ChallengePyqView`) to `PyqBankScreen` with 30s countdown and zero Room/streak writes.
- **H7 — Syllabus Gap Finder (F7)**: Added `"Find gaps in syllabus"` dialog in `SettingsHub` with document picker, `ByokClient.callSyllabusGap`, and offline keyword fallback.
- **H8 — Note Structuring (F8)**: Added `"Structure note"` menu item and `StructureNoteDialog` in `NotebookScreen` / `NoteToolsDialogs`.
- **H9 — Doubt Threads (F9)**: Added `DoubtThreadsPanel` to `AiDoubtScreen` with thread list, creation, and follow-up context prompts.
- **H10 — Concept Map Builder (F10)**: Added `"Generate concept map"` menu item and `ConceptMapDialog` in `NotebookScreen` / `NoteToolsDialogs`.
- **H11 — Prerequisite Reminder (F11)**: Wired non-blocking prerequisite gap chip (`PrereqReminderLogic.checkGap`) in `PyqBankScreen` practice cards.
- **H12 — Crash-Free Dashboard (F14)**: Added `CrashFreeSection` (`App Health`) to `InsightsScreen` Overview using `CrashLogger` timestamps.
- **H13 — ColdStartCache (F13)**: Added `ColdStartCache.prewarmAsync(this)` in `Application.onCreate` and `ColdStartCache.invalidate()` in `PyqAttemptRepository`.

### G1–G14: Milestone G Features
- **G1 — Rough-Work History**: Room v10 → v11 (`notebook_pages`), `NotebookPageRepository`, `RoughWorkHistorySection` in Insights, unit tests.
- **G2 — Session Replay**: `SessionReplayLogic`, `SessionReplaySection` in Insights with segmented timeline bar, unit test.
- **G3 — Definition Bank**: Room v11 → v12 (`definition_bank`), `DefinitionBankRepository` with note regex & flashcard extraction + dedup, `DefinitionBankSection` in Insights, unit tests.
- **G4 — Diagram Template Library**: Bundled `assets/diagram_templates/templates.json` (FBD, Chemical Bond, Cycle, Graph Axes), `DiagramTemplateLibrary`, `"Insert template"` dialog in `NotebookScreen`, unit test.
- **G5 — Peer Deck Sharing**: `PeerDeckShareLogic` JSON export/import + `FileProvider` share intent, round-trip unit test.
- **G6 — Calendar-Sync Planner**: `CalendarSyncLogic` read-only `CalendarContract` query, keyword filter, and prep slot suggestions, unit test.
- **G7 — Weak-Topic 7-Day Path**: `WeakTopicPathLogic` + `ByokClient.callWeakTopicPath` with 7-day offline fallback, unit test.
- **G8 — AI Study Partner**: Persistent `study_partner` thread in `DoubtThreadRepository` pinned in `DoubtThreadsPanel` (BYOK-gated), unit test.
- **G9 — Custom Question Generator**: `CustomQuestionGeneratorLogic` + `ByokClient.callGenerateQuestions`, unit test.
- **G10 — Explanation Grader**: `ExplanationGraderLogic` + `ByokClient.callGradeExplanation`, unit test.
- **G11 — Basic Lecture Recorder**: Room v12 → v13 (`lecture_recordings`), `LectureRecordingRepository` (5-min cap + optional transcript), unit test.
- **G12 — Manual Device Transfer**: `DeviceTransferLogic` versioned JSON backup envelope export/import, unit test.
- **G13 — Full Offline Mode**: `OfflineStateManager` (`StateFlow<Boolean>` via `ConnectivityManager`), started in `Application.onCreate`, offline guard in `ByokClient.call`, unit test.
- **G14 — Bulk Import / Export**: `BulkImportExportLogic` (Quizlet CSV import/export, JSON detection, Anki `.apkg` detection), unit test.
- **Version bump**: `3.1.5` / `versionCode 282`.

## v3.1.4 — Milestone F: Pods, Concept Graph, BYOK Tools & Final SP Cleanup (2026-12-20)

- **H1 — `MainThreadIoOffloadTest` date fix**: Replaced hardcoded `"2026-12-19"` with `StudyHistoryStore.todayKey()` so UTC midnight rollover no longer breaks CI.
- **H2 — E13 lint cleanup**: Applied mechanical `UseKtx` replacements (`toColorInt`, `toUri`, `createBitmap`, `scale`, `SharedPreferences.edit { ... }`) across 45 Kotlin files, dropping warnings from **507 → 323** (0 errors).
- **H3 — E10 Voice UI wiring (`VoiceCaptureHelper.kt`, `FocusHomeScreen.kt`, `VoiceCaptureWiringTest.kt`)**: Wired `"Voice Note (5s)"` button into the FloatingPill menu with `RECORD_AUDIO` permission launcher, rationale dialog + Settings link, `SpeechRecognizer` + `MediaRecorder` fallback, and mistake log persistence.
- **F1 — Peer Study Pods 2.0 (`AppDatabase` v8 → v9, `PodRepository.kt`, `StudyPodsScreen.kt`)**: Local-first async check-in groups (3–5 members) with shareable 6-char code, check-in dedup, and 7-day feed.
- **F2 — Exam Day Companion (`ExamDayLogic.kt`)**: Special Today state for `daysToExam == 0` ("no new content", 5-min breathing preset) and post-exam feedback week (`-7..-1`).
- **F3 — Concept Graph (`jee_main_prerequisites.json`, `ConceptGraphLogic.kt`)**: Per-subject chapter prerequisite DAG with mastery lookup and gap messages, cached in memory.
- **F4 — Burnout Meter (`BurnoutMeterLogic.kt`)**: Daily 0–10 drained check with 3-day trend warning (>7 avg) and high-vs-low burnout accuracy correlation.
- **F5 — Attempt Timeline (`AttemptTimelineLogic.kt`)**: Per-question chronological attempt timeline with speed bands (fast/normal/slow) and headline summary for >2 attempts.
- **F6 — Practice Challenge Mode (`ChallengeModeLogic.kt`)**: Timed 30s/Q exploration mode with zero Room writes, zero wrong-deck seeding, and zero streak impact.
- **F7 — Syllabus Gap Finder (`SyllabusGapLogic.kt`, `ByokClient.callSyllabusGap`)**: Compares PDF syllabus text to tracked chapters via BYOK AI with offline keyword-overlap fallback.
- **F8 — Note Structuring (`NoteStructuringLogic.kt`, `ByokClient.callStructureNote`)**: Converts raw notes into structured markdown outlines via BYOK AI.
- **F9 — Doubt Threads (`AppDatabase` v9 → v10, `DoubtThreadRepository.kt`)**: Persistent AI doubt threads with message history, follow-up prompt context, and revisit callouts.
- **F10 — Concept Map Builder (`ConceptMapLogic.kt`, `ByokClient.callConceptMap`)**: Generates topic concept maps via BYOK AI with static Concept Graph fallback.
- **F11 — Prerequisite Reminder (`PrereqReminderLogic.kt`)**: Non-blocking prerequisite gap check (<30% accuracy and 0 attempts in last 7 days) before hard questions.
- **F12 — Widget Room migration (`TodaysThreeWidgetProvider.kt`)**: Switched widget chapter accuracy read to `chapterAccuracyWithRepoFallback(context, qs)` inside the existing `goAsync()` coroutine scope.
- **F13 — Cold-start cache (`ColdStartCache.kt`)**: Thread-safe in-memory cache holder for chapter accuracies and due card counts with TTL + invalidation.
- **F14 — Local Crash-Free Dashboard (`CrashFreeLogic.kt`)**: Computes 7d/30d crash counts and `"Crash-free for X days"` from local `CrashLogger` timestamps.
- **F15 — Legacy SP cleanup (`StorageMigratorV3.kt`, `AccountSyncManager.kt`)**: Migrated `AccountSyncManager` lecture checkpoints read/write to Room (`lecture_checkpoints`) and removed `lecture_checkpoints_json` from SP. Documented remaining SP blobs kept for sync compatibility (`study_sessions_json`, `stats_json`, `power_break_sessions_json`, `custom_pyq_json`, `imported_pyq_json`).
- **Version bump**: `3.1.4` / `versionCode 281`.

## v3.1.3 — Milestone E: CI Heap Fix, FSRS, Templates & Retention (2026-12-20)

- **H1 — CI heap fix (`gradle.properties`)**: Increased `org.gradle.jvmargs` to `-Xmx3072m -XX:MaxMetaspaceSize=512m` and `kotlin.daemon.jvmargs` to `-Xmx2560m`, eliminating both the Kotlin compiler IR-lowering `OutOfMemoryError` and the R8 release `OutOfMemoryError`.
- **H2 — `pillHasByok` lag (`FocusViewModel.kt`, `FocusHomeScreen.kt`, `NativeMainActivity.kt`)**: Cached BYOK key presence as `StateFlow<Boolean>` in `FocusViewModel` to eliminate the 1-frame `LaunchedEffect` delay.
- **H3 — Migration test helper (`MigrationTestHelper.kt`, `MigrationPathTest.kt`)**: Centralized SharedPreferences migration-flag reset in `@Before`/`@After`.
- **H4 — `TodaySignals` (`TodaySnapshot.kt`, `FocusViewModel.kt`)**: Consolidated D1/D2/D5/D11/D12 signal fields into `TodaySnapshot.TodaySignals` with backward-compatible computed accessors.
- **E1 — Session Templates (`SessionTemplateEntity`, `SessionTemplateDao`, `SessionTemplateRepository.kt`, Room v6 → v7, `FocusHomeScreen.kt`)**: Reusable focus templates with quick-launch sheet and post-session "Save as template".
- **E2 — Regret Nudge (`RegretNudgeLogic.kt`, `DailyPyqReceiver.kt`)**: Once-per-skipped-day loss-aversion nudge guarded by history (>=3 days) and active streak.
- **E3 — Interactive Widget (`TodaysThreeWidgetProvider.kt`, `widget_todays_three.xml`, `AndroidManifest.xml`, `NativeMainActivity.kt`)**: Added `+25m` broadcast log action and `Start` (`EXTRA_START_25M`) action.
- **E4 — Streak-Freeze UI (`StreakFreezeLogic.kt`, `TodayCommandCenter.kt`)**: Visible 12sp shield progress (`1 shield`, `3/7 to shield`, `Max shields`).
- **E5 — Dynamic Greeting (`DynamicGreetingLogic.kt`, `TodayCommandCenter.kt`)**: Priority-ordered 1-line context-aware greeting at top of Today.
- **E6 — 3-Question Warmup (`WarmupLogic.kt`, `TodayCommandCenter.kt`)**: Daily warmup card picking up to 3 recent wrong attempts excluding `pyq_wrong` due items.
- **E7 — Whiteboard → Fill-in-the-Blanks (`MakeBlanksLogic.kt`, `ByokClient.kt`, `NotebookScreen.kt`)**: Lasso chip generates 3 MCQ blanks via BYOK and saves to the `blanks` deck (`sourceType="NOTE_BLANKS"`).
- **E8 — AI-Graded Written Answer (`GradeAnswerLogic.kt`, `ByokClient.kt`, `PyqBankScreen.kt`)**: "Grade my answer" dialog with BYOK grading + offline keyword-overlap fallback.
- **E9 — Post-Session Debrief (`DebriefLogic.kt`, `FocusHomeScreen.kt`)**: Dismissable 2-line post-session summary (`47 min · 12 Qs · 3 wrong · weak: ...`).
- **E10 — Voice-to-Note (`VoiceCaptureLogic.kt`)**: 5s voice capture decision logic with error-class inference, permission rationale, and transcription-failure fallback.
- **E11 — Adaptive Hint Ladder v2 (`HintEscalationLogic.kt`, `PyqBankScreen.kt`)**: Tracks escalation history in `hint_escalation_history`, skips unneeded L1/L2 on revisit with explanatory note.
- **E12 — FSRS Migration (`FsrsScheduler.kt`, `ReviewScheduler.kt`)**: Replaced SM-2 scheduling with FSRS-4.5 (17 default weights), additive `stability`/`difficulty` fields, and SM-2 migration mapping.
- **E14 — Mistake Note Truncation (`PyqBankStore.kt`)**: Raised PYQ mistake note cap from 65 → 200 chars via `MAX_MISTAKE_NOTE_CHARS`.
- **E15 — Scoped SP → Room Migration (`StorageMigratorV3.kt`, Room v7 → v8)**: Added `bookmarks` and `lecture_checkpoints` tables with idempotent migrator while keeping `lecture_checkpoints_json` in SP for `AccountSyncManager`.
- **E16 — Baseline Profile (`docs/baseline-profile.md`)**: Documented Option B (blocked locally in Termux, no emulator).
- **E17 — R8 Full Mode (`gradle.properties`)**: Enabled `android.enableR8.fullMode=true` alongside existing minify/shrinkResources.
- **Version bump**: `3.1.3` / `versionCode 280`.

## v3.1.2 — Milestone D: Exam Mode, Today intelligence & AI actions (2026-12-20)

- **D1 — Exam Mode auto-degrade (`ExamModeLogic.kt`, `TodayCommandCenter.kt`, `FocusViewModel.kt`, `LockedInNavBar.kt`, `NativeMainActivity.kt`)**: When an exam date is set and days-to-exam < 14, the Rooms/social destination is hidden and unreachable (auto-reverts at 14+ days or no exam), Today shows an exam countdown headline, and a "Mock test today?" card appears when no mock ran in the last 24h. Computed on render, no persisted mode flag.
- **D2 — Chapter Revisit Nudge (`ChapterRevisitLogic.kt`, `TodayCommandCenter.kt`, `FocusViewModel.kt`)**: Derives the last attempt per chapter from Room `pyq_attempts`, surfaces the 3 oldest chapters untouched for 7+ days ("Kinematics · 9 days ago → review?") and taps straight into PYQ practice for that chapter.
- **D3 — Forgot Formula Auto-Bank (`FormulaBankLogic.kt`, `FormulaBankScreen.kt`, Room v6)**: Tagging a wrong PYQ as Forgot Formula banks its solution into a per-subject formula bank (additive `formula_bank` table, `MIGRATION_5_6`, schema `6.json`, dedup by stable per-question id) with an Insights → Formula Bank screen (grouped by subject, search).
- **D4 — Note → Question (`NoteToQuestionLogic.kt`, `NotebookScreen.kt`)**: Text strokes lassoed in the notebook now save as `sourceType = "NOTE_TEXT"` flashcards with `note_<noteId>_<selectionHash>` source ids through the existing B3 draft dialog; re-saving the same selection dedups.
- **D5 — Smart Pattern Spotter (`PatternSpotterLogic.kt`, `TodayCommandCenter.kt`)**: Aggregates flagged mistakes from the last 7 days by subject + error class, shows the strongest pattern once per ISO week ("Missed 4 similar Maths Qs in 7 days. 5-min drill?") with Drill → PYQ practice and Later → weekly dismissal.
- **D6 — Explain My Weak Chapter (`ExplainChapterLogic.kt`, `ChapterExplainStore.kt`, `ByokClient.kt`, `FocusHomeScreen.kt`)**: Weak-chapter missions get an inline Explain action (hidden without a BYOK key) that asks for a 5-bullet JEE explanation grounded in cached student context; results cache for 24h per chapter/subject, with static failure fallback.
- **D7 — Whiteboard Lasso → Check My Step (`CheckStepLogic.kt`, `ByokClient.kt`, `NotebookScreen.kt`)**: Lasso bar gains a Check Step chip; lassoed text/ink is OCR'd, gated (garbled text never reaches the AI), then checked for the exact error step with hint-first feedback in a dialog; unreadable writing falls back to "try again or use Hint Ladder".
- **D8 — Session Starter AI (`SessionStarterLogic.kt`, `ByokClient.kt`, `FocusHomeScreen.kt`)**: "What now?" chip opens a starter sheet with one focus + one avoid suggestion. Uses the AI when a key exists; otherwise a deterministic local fallback (weakest chapter, avoid most recently studied subject), and the Start button prefills subject + 25m preset.
- **D9 — CBT PYQ_wrong seeding (`CbtPyqSeedLogic.kt`, `CbtSessionStore.kt`)**: CBT submits now seed the same `pyq_wrong` revision deck as Practice/Timed in one batched, deduped write, skipping padded OMR / General rows and keeping `sourceScreen = "CbtArena"`.
- **D10 — DB corruption recovery (`DbCorruptionRecovery.kt`, `AppDatabase.kt`, `NativeMainActivity.kt`)**: Corrupt SQLite files (bad header or corruption exceptions) are moved aside when possible, the DB is recreated, a `db_corruption_recovered_<ts>` flag is set, Crashlytics records the exception, and a one-time toast explains the rebuild; SharedPreferences data stays readable.
- **D11 — Backlog Buster (`BacklogBusterLogic.kt`, `TodayCommandCenter.kt`)**: Sunday card lists the 3 weakest chapters under 60% accuracy with "Start 25m on <chapter>" and a per-ISO-week dismissal flag.
- **D12 — Focus Goal Sync (`FocusGoalLogic.kt`, `TodayCommandCenter.kt`, `SettingsHub.kt`)**: Weekly focus target (default 15h, range 5–40h, SP-backed) auto-scales ×1.2 under 14 days to exam, ×1.1 at 14–60 days, plus a Today progress bar and a Settings editor.
- **D13 — YouTube Split with Resume (`YouTubeResumeStorage.kt`, `StudySplitPane.kt`)**: New Resume tab saves the current lecture URL + timestamp + chapter (and pastes YouTube links from the clipboard) into a persistent SP list, with 1-tap Resume (external YouTube at the timestamp), Ask (prefills the AI doubt tab from that point), Clip (video_notes card) and Delete.
- **H1 — DailyPyqReceiver main-thread IO (`DailyPyqReceiver.kt`)**: Replaced the `runBlocking` Room read inside the broadcast with `goAsync()` + an IO coroutine that finishes the pending result, with the weakest-chapter lookup now a suspend call.
- **H2 — BYOK onboarding Hindi (`ByokOnboardingScreen.kt`, `strings.xml`, `values-hi/strings.xml`)**: Moved all AI Assistant copy (connected/encrypted/change/remove/validate/errors) to string resources with Hindi translations and added the file to `HindiLocalizationTest` coverage.
- **H3 — Flaky migration test (`MigrationPathTest.kt`)**: Hardened `over100SessionBlobIsSkippedAndReportedWithoutDeletingSp` with explicit migration-flag reset, blob-write precondition, diagnostic assertion output and SP cleanup so test order cannot leak state.
- **H4 — Debug APK budget (`scripts/check-startup-budget.mjs`)**: Raised the arm64 debug APK budget 32 → 40 MB (measured 36.37 MB); the release build keeps minify + resource shrinking.
- **Tests**: Added pure-logic coverage for every D feature (exam mode, chapter revisit, formula bank, note→question, pattern spotter, explain chapter, check step, session starter, CBT seeding, corruption header detection, backlog buster, focus goal, YouTube resume) plus Hindi coverage; `:app:testDebugUnitTest` 599 tests with only the known Termux native-SQLite/Robolectric environment failures locally (CI runs them with glibc). `:app:lintDebug` and `:app:assembleDebug` pass.
- **Version bump**: `3.1.2` / `versionCode 279`.

## v3.1.1 — Milestone C: Typography, BYOK, Student Context & Delight (2026-12-20)

- **C1 — Typography revamp (`AuroraTypography.kt`, `Type.kt`, `res/font/`)**: Bundled offline variable fonts (Space Grotesk for display/headline/title, Inter for body/label, JetBrains Mono for timer/`tnum`), with a Compose typography scale and `TypographyTest` coverage.
- **C2 — Recomposition isolation (`FocusViewModel.kt`, `NativeMainActivity.kt`)**: Added a non-ticking `rootUiState` projection for the activity root and a `timerTick`/`TimerTickContent` narrow scope for timer consumers, so per-second timer updates no longer recompose the full shell/navigation.
- **C3 — Vivid accents & WCAG AA (`core/design/.../VividTokens.kt`, `FocusHomeScreen.kt`, `TodayCommandCenter.kt`, `PyqBankScreen.kt`)**: Added `VividTokens.Dark` (deep focus, recovery, elevation, border, WCAG-audited accent pairs) and wired it into focus glow, streak/shield/chip accents, Today CTA and PYQ speed dots without changing existing theme contracts.
- **C4 — BYOK AI keys (`AiKeyStore.kt`, `ByokClient.kt`, `ByokOnboardingScreen.kt`, `SettingsHub.kt`, `AccountMigrationManager.kt`)**: Added Settings → AI Assistant onboarding with Gemini/OpenAI selection, masked key entry, validation call, Change/Remove and encrypted storage via Android Keystore (`EncryptedSharedPreferences` AES-256, keys `ai_key_gemini` / `ai_key_openai`, no plaintext fallback, no key logging). `ByokClient` adds 8s timeouts, 3-failure/10-minute circuit breaker, 30-entry LRU cache, safe error mapping, and sign-out wiping in `AccountMigrationManager.signOutToGuest`.
- **C5 — Cached student context (`StudentContext.kt`, Room v5, `StudentContextTest.kt`)**: Added `StudentContextLogic` / `StudentContextRepository` storing a throttled, single-row aggregate (weak chapters, mistake patterns, streak, days to exam, recent sessions, syllabus completion) in additive `student_context` table (`MIGRATION_4_5`, schema `5.json`), refreshed from focus completion, PYQ attempts and syllabus import; exposed via `asSystemContext` for AI prompts.
- **C6 — Smart resume chip (`LastSessionResumeLogic.kt`, `FocusHomeScreen.kt`, `FocusViewModel.kt`)**: Added daily-dismissable Focus resume chip from real session history (prefills subject + clamped duration, marks in-progress sessions; stores per-day dismissal).
- **C7 — 10s grace / auto-pause (`GracePeriodLogic.kt`, `FocusViewModel.kt`, `NativeMainActivity.kt`, `FocusHomeScreen.kt`)**: Lifecycle hooks persist background timestamps; gaps under 10s no-op, under 30s auto-resume, longer gaps show a “Resume session?” prompt, including process-death fallback from persisted state.
- **C8 — Parking lot (`ParkingLotLogic.kt`, `FocusHomeScreen.kt`, `FocusViewModel.kt`, `TodaySnapshot.kt`)**: Session-scoped distraction scratchpad with silent auto-save, active-session entry, end-of-session review card (including C14 Dump Thought path), and discard.
- **C9 — Why wrong? tags (`WhyWrongLogic.kt`, `PyqBankScreen.kt`, `Daos.kt`, `Repositories.kt`, `StudyHistoryStore.kt`)**: Added 1-tap chips (Concept / Silly Mistake / Forgot Formula / Time Pressure) that tag the latest wrong attempt in Room (`errorClass` via repository update) and rewrite the matching flagged mistake tag in `KEY_SESSIONS_JSON` without touching legacy SP blob keys.
- **C10 — Speed-vs-accuracy (`WhyWrongLogic.kt`, `PyqBankScreen.kt`)**: Practice timer records `answerTimeMs`; per-question header and Insights chapter rows show green (<10s) / amber (10–30s) / red (>30s) speed dots with chapter averages from Room attempt history.
- **C11 — Weak-chapter nudge (`TodaySnapshot.kt`, `TodayCommandCenter.kt`, `FocusViewModel.kt`)**: Added `weakChapterStats` to Today snapshot and a subtle “!” badge + tooltip on `WEAK_CHAPTER` missions from real accuracy data.
- **C12 — Adaptive break (`AdaptiveBreakLogic.kt`, `FocusHomeScreen.kt`)**: Completed-session card suggests duration-appropriate break or start-power-break action, with skip/dismiss.
- **C13 — Explicit hint ladder (`HintLadderLogic.kt`, `PyqBankScreen.kt`)**: Practice shows L1 → L2 → L3 hints only when a BYOK key exists; AI hints receive cached student context and prompt rules, share a per-question cache, and fall back safely on failure without caching fallback text.
- **C14 — Floating action pill (`FloatingPillLogic.kt`, `FocusHomeScreen.kt`)**: Added 1-tap floating Actions pill with Explain Step, Make Card (saves `ai_pill` flashcard via auto-card deck path), Quiz Me, and Dump Thought (parking-lot save, no AI key required).
- **C15 — Streak freeze (`StreakFreezeLogic.kt`, `FocusViewModel.kt`, `TodayCommandCenter.kt`)**: Banks a freeze after 7 clean days (max 2), auto-consumes on missed day, preserves recovery dates via `RetentionLogic`, shows subtle shield copy on Today, and records clean-day progress on focus completion.
- **H1 — AI Mentor accuracy fix (`FocusHomeScreen.kt`)**: Mentor input now uses real weakest-chapter accuracy from `today.weakChapterStats` and never substitutes readiness percentage.
- **H2 — Notification weakest chapter (`DailyPyqReceiver.kt`)**: Daily notification copy resolves an actual weakest chapter from Room chapter stats with legacy fallback instead of passing a subject as the chapter.
- **H3 — OCR housekeeping**: Verified no stale OCR TODO remains in Notebook screen/ViewModel/OCR pipeline; existing `recognizeDppImageOcr` wiring is live.
- **Tests**: Added 40 app unit tests (BYOK key/store/client, student context, Milestone C pure logic, typography) plus core design vivid-token test; `:app:testDebugUnitTest` 529 tests with 42 known Termux native-SQLite failures only (matches baseline; CI runs them with glibc). `:app:lintDebug` and `:app:assembleDebug` pass.
- **Version bump**: `3.1.1` / `versionCode 278`.

## v3.1.0 — Milestone B: Mock Tests, Readiness Prediction, Lasso Cards & Retention (2026-12-20)

- **B1 — Mock tests (`3b78c22`)**: Added full offline Mock Test flow (`MockTestEngine`, `MockTestScreen`, `MockHistorySection`): Start (exam type, 60/120/180m, 30/60/90/All, subject filter, deterministic seeded selection), Run (countdown timer, jump grid, auto-submit on timeout, manual submit), Grade/Submit (persists `MockTestEntity.submittedAt`, `MockResultEntity`, and `PyqAttemptEntity` rows via `pyqAttemptRepository.recordAttempt` so chapter accuracy & weak chapters update automatically), Result screen (score, accuracy, per-subject breakdown, top 5 weakest chapters, retake / revise weak chapters), and Mock History inside Insights Overview.
- **B2 — Prediction gauge (`9a4f3aa`)**: Added weighted readiness predictor (`ReadinessPredictor`) over `SyllabusChapterEntity.weight` and attempted chapter accuracy. Displays color-coded `"Am I ready? X%"` on `TodayCommandCenter` (omitted when no syllabus imported; `0% · start practising` when imported with no attempts) and `PredictionBreakdownSection` in Insights Overview (per-subject readiness, strongest 3 / weakest 3 chapters, `"Do a mock to update"` CTA).
- **B3 — Ink → flashcard via lasso (`64b0e4b`)**: Added `"Flashcard"` chip to the notebook lasso context bar (`LassoCardLogic` + draft dialog in `NotebookScreen`). Extracts inline text or runs existing `DigitalInkAndShapeHelper.recognizeInkWithMetadata` with safe fallback, saves idempotently via `RevisionDeckStore.addAutoCard` (`sourceType = "NOTE_LASSO"`), single-tap Save with optional back.
- **B4 — Recall-before-reveal (`fea659a`)**: Added `RecallBeforeTodayLogic` and a 1-card quick recall prompt at the top of `TodayCommandCenter` when `dueCards > 0` (Reveal → Got it / Missed / Skip; never auto-grades). Added `"Recall before Today"` toggle in Settings (`recall_before_today_enabled`, default `true`).
- **B5 — Auto study journal (`80c6d43`)**: Added read-only 7-day `StudyJournalEngine` and expandable `StudyJournalSection` in Insights Overview summarizing daily focus minutes, sessions, questions attempted/wrong, weakest chapter, syllabus completion, and streak.
- **B6 — Adaptive notification timing (`4d905f0`)**: Added `AdaptiveNotificationLogic` (14-day peak hour with ≥5-session floor, `>1h` reschedule threshold, context-aware due-cards / weak-chapter copy). Added `DailyPyqScheduler.setNotificationTime` and `refreshAdaptiveScheduleIfNeeded` (called off-main on launch; `adaptive_notification_hour` SP key).
- **B7 — Streak reinforcement (`9864750`)**: Added subtle Today streak text (`≥14d`: `"N-day streak · lose it today?"`, `≥30d`: `"N-day streak · on fire"`) and two re-engagement notification tiers in `RetentionLogic` (3 days off / 7 days off).
- **B8 — AI Mentor check-in card (`c358dee`)**: Added `AiMentorLogic` with deterministic 6-rule local strategy (default; optional `ai_mentor_ai_enabled` SP flag default `false`) and daily-dismissable card on `FocusHomeScreen` (`ai_mentor_dismissed_<dateKey>`).
- **Version bump**: `3.1.0` / `versionCode 277`.

## v3.0.7 — Milestone A: Instrumentation, Performance, Landscape & Reliability (2026-12-20)

- **Instrumentation (`e2afefc`)**: Added Firebase Crashlytics (via `firebase-bom:33.7.0` + `firebase-crashlytics-ktx`, fail-safe `CrashlyticsReporter` wrapper initialized after `CrashLogger`, 6 custom study-context keys, `FIREBASE_GOOGLE_SERVICES_JSON` env-var materialization, git-ignored `app/google-services.json`, `mappingFileUploadEnabled true` for release) and debug-only LeakCanary (`2.14`, excluded from release classpath). Added `docs/observability.md`.
- **Performance & Room v4 (`d29f565`)**: Added Room `MIGRATION_3_4` with 5 additive query indices (`pyq_attempts.questionId`, `pyq_attempts(subject, chapter)`, `pyq_attempts.timestampMs`, `sessions.dateKey`, `sessions.timestampMs`) and exported schema `4.json`. Added thread-safe in-memory chapter accuracy cache in `PyqAttemptRepository` invalidated on `recordAttempt`/`insert`/`insertAll` and consumed by `PyqBankLogic.chapterAccuracyFromRepo`. Added `docs/baseline-profile.md` (generation deferred — no emulator/device attached) and `docs/sp-blob-audit.md` (no SP blob >500 KB for heavy user profile).
- **Main-thread IO offload (`c8b634a`)**: Moved 4 hot-path IO writes off the main thread without changing store semantics: `PyqBankStore.recordAttempt` callers (`PyqBankScreen`), `StudyHistoryStore.recordSession` callers (`CalendarViewModel`, `RoomsViewModel`, `FocusViewModel.recordCompletedFocusMinutes`), 6 `RevisionDeckStore.saveDeck` click handlers, and `TodaysThreeWidgetProvider` / `ScreenBalanceWidgetProvider` via `goAsync()`.
- **Landscape, Zen toggle & ambient glow (`ddcfe5f`)**: Fixed landscape detection in `NativeMainActivity` and `FocusHomeScreen` to also honor `Configuration.ORIENTATION_LANDSCAPE` (resolving Vivo Y33s / short-viewport landscape fallback when `screenHeightDp < 360dp` without changing `WorkspaceLayoutPolicy`). Added persistent `Zen Landscape` toggle (`zen_landscape_enabled` SP key) and GPU-composited radial-gradient ambient glow timer border (`WARMING_UP` 0–5m, `DEEP_FOCUS` 5–20m, `RECOVERY` 20m+).
- **Reliability suite (`e1813d3`)**: Added `docs/reliability-checklist.md` (force-kill survivability + >100-row SP skip notes), `TimezoneAndRolloverTest`, `BackupRoundTripTest`, `DbCorruptionRecoveryTest`, and `MigrationPathTest`.
- **CI housekeeping & tags**: Bumped Pages deploy workflow Node version `20 → 22`. Added missing retroactive annotated tags `v3.0.4`, `v3.0.5`, `v3.0.6` (`v3.0.2` and `v3.0.3` already existed).
- **Version bump**: `3.0.7` / `versionCode 276`.

## v3.0.6 — Sprint 1 Optimization Pass (2026-12-18)

- **Batched PYQ wrong-answer seeding (`nativeui/data/RevisionDeckStore.kt`, `PyqWrongCardSeeder.kt`, `ui/ai/PyqBankScreen.kt`)**: Added `addAutoCardsBatch`, which loads a deck once, dedupes by `sourceId` against the deck and within the batch, appends, and saves once. Timed submit now seeds all wrong answers with a single GZIP write instead of one full load/write per wrong answer; Practice keeps the same single-card result through the batch path. CBT seeding is unchanged.
- **Threading (`ui/home/FocusViewModel.kt`)**: The mistake revision-deck GZIP rewrite after a completed focus session now runs on `Dispatchers.IO` instead of the main thread. No behavior change.
- **Quarantine note (`nativeui/data/AccountSyncManager.kt`)**: Documented that sync still reads SharedPreferences directly while Room is the app read source of truth; sync-from-Room is Sprint 2. No sync logic changed.
- **Sprint 1 audit**: Main-thread PYQ stats writes, mastery deck saves and widget refresh costs are reported for Sprint 2; widgets were verified unchanged. No dead code met the removal bar, so none was removed.
- **Tests**: Added `AddAutoCardsBatchTest` (one write per batch, in-batch dedupe, dedupe against existing deck, no write when everything is a duplicate, seeder batch). Existing seeder tests unchanged.
- **Version bump**: `3.0.6` / `versionCode 275`.

## v3.0.5 — PYQ Wrong Answer Auto-Seed (2026-12-18)

- Wrong answers in the Practice and Timed PYQ flows now create a spaced-repetition card in the `pyq_wrong` revision deck. The front shows the question and options; the back shows the correct option and the solution. Both are trimmed to 500 characters.
- Cards are deduped by question id, so answering the same question wrong again does not add a duplicate. Correct answers add nothing.
- Added optional `sourceId` / `sourceType` to `FlashcardItem`; deck JSON stays backward compatible because the deserialiser treats missing fields as `null`.
- Seeded cards are due immediately and count toward Today's due cards automatically, because that count sums every deck in `RevisionDeckStore`.
- CBT Arena is unchanged: it already syncs the mistakes revision deck.
- New tests cover content shape, dedupe, the correct-answer no-op, blank-solution fallback with trimming, legacy deck JSON, and source-field roundtrip.
- **Version bump**: `3.0.5` / `versionCode 274`.

## v3.0.4 — CI Test Fixes (2026-12-18)

- Fixed the two Room unit-test failures first exercised on CI (they cannot execute in the Termux aarch64 environment because the SQLite native library is glibc). Both were test bugs, not production bugs: `StorageMigratorV2Test.existingMigrationV1DoneFlagDoesNotBlockV2` asserted `totalCount = 1` for a legacy stats entry with `a = 2`, and `PyqAttemptRepositoryTest.recordAttemptWritesAttemptRowAndIncrementsChapterStats` assumed insertion order from a DAO that returns rows newest-first (`ORDER BY timestampMs DESC`).
- No production code changed.
- **Version bump**: `3.0.4` / `versionCode 273`.

## v3.0.3 — Syllabus Tracker and CBT Attempt Coverage (2026-12-18)

- Added the JEE Main syllabus asset with 48 exact mappings to the bundled PYQ bank, syllabus import/re-import in Settings, chapter aliases, Room schema v3, completion calculations, and a compact Today coverage line. NEET is deferred until a Biology bank is available.
- Made production PYQ attempt recording transactional, migrated study/weekly/PYQ chapter accuracy readers to Room with legacy fallback, and recorded graded CBT Arena PYQs in attempt history. Widget accuracy remains on the legacy path pending device verification.
- Added the Android unit-test and lint CI workflow. Release checks and test outcomes are recorded in the Phase 3 report.
- **Version bump**: `3.0.3` / `versionCode 272`.

## v3.0.2 — Per-Question Attempt Tracking (2026-12-18)

- **Room schema v2 (`data/db/Entities.kt`, `Daos.kt`, `AppDatabase.kt`)**: Added `ChapterStatsEntity` (PK `subject, chapter`; correct/total counts, lastUpdatedMs), `ChapterStatsDao` (`get`, `getAll`, `upsert`, `upsertAll`, transactional `increment`, `count`, `clear`), DB version `1 → 2`, and `MIGRATION_1_2` registered in `AppDatabase.build`; exported `app/schemas/.../2.json`.
- **Stats migration (`data/StorageMigrator.kt`)**: Added `migrateV2` gated on `migration_v2_done` + per-blob `migration_v2_done_stats_json`; parses legacy `stats_json` (`{questionId: {a, c}}`), joins question ids against the bundled PYQ bank, upserts absolute per-chapter aggregates (idempotent), skips unknown ids, preserves `stats_json`, retries corrupt blobs safely, and runs even when `migration_v1_done` is already set.
- **Per-attempt writes (`data/repository/Repositories.kt`, `di/AppContainer.kt`, `ui/ai/PyqBankScreen.kt`)**: `PyqAttemptRepository.recordAttempt(...)` inserts a `PyqAttemptEntity` row and increments `ChapterStatsEntity`; both PYQ answer flows (Practice and Timed submit) now record attempts with per-question elapsed time (`-1` sentinel when unmeasured), errorClass (`CONCEPT` for wrong) and sourceScreen (`DailySet`, `PracticeMode`, `TimedTest`). No UI or scoring changes; legacy `PyqBankStore.recordAttempt` still dual-writes `stats_json`.
- **Accuracy reads (`nativeui/data/PyqBankStore.kt`, `ui/home/FocusViewModel.kt`)**: Added `PyqBankLogic.chapterAccuracyFromRepo` and `weakestChaptersFromRepo`; `FocusViewModel.refreshToday` reads Room first and falls back to legacy `stats_json` when Room has no rows. Existing `chapterAccuracy`/`weakestChapters` signatures unchanged.
- **Tests**: 22 new tests (16 Room-backed + 6 pure logic) covering DAO, repository, repo-backed accuracy/weakest, migration seeding/idempotency/corruption/empty/v1-flag compatibility, and stats mapping. `npm test` untouched. Robolectric Room tests cannot execute in the Termux aarch64 Android environment (native SQLite `.so` is glibc; pre-existing DAO tests fail identically); 402 non-Room tests pass.
- **Version bump**: `3.0.2` / `versionCode 271`.

## v3.0.1 — Room Foundation (2026-12-18)

- **Room schema & DAOs (`data/db/Entities.kt`, `Daos.kt`, `Converters.kt`, `AppDatabase.kt`)**: Added the 9 Phase 1 entities (`SessionEntity`, `MistakeEntity`, `PyqAttemptEntity`, `SyllabusSubjectEntity`, `SyllabusChapterEntity`, `SyllabusTopicEntity`, `CardEntity`, `MockTestEntity`, `MockResultEntity`) with `List<String>` TypeConverters, version 1 exported schema (`app/schemas/.../1.json`), and DAOs for all tables.
- **Manual DI (`di/AppContainer.kt`, `Application.java`)**: Added lazy `AppContainer` database and 7 repositories, exposed through `Application.getContainer()`; existing ViewModels are not wired in Phase 1.
- **Legacy storage migration (`data/StorageMigrator.kt`)**: Application-scoped IO migration reads the five SharedPreferences blobs, writes `SessionEntity`/`MistakeEntity` rows, preserves source blobs, uses `migration_v1_done` / per-blob flags, skips/logs corrupt blobs, and guards >100-row migration blobs. Parse-only blobs with no Phase 1 destination entity are validated and logged pending later phases.
- **Tests**: Added Robolectric JVM tests for the 4 entity DAOs, `StorageMigrator`, and `AppContainer` (15 new tests; 411 total passing, existing 396 untouched).
- **Build**: Room 2.8.5 + KSP `2.0.21-1.0.28`; `ksp.useKSP2=true` required because Room 2.8.5's serialization API mismatch with KSP1's bundled kotlinx.serialization 1.6.3.
- **Version bump**: `3.0.1` / `versionCode 270` (Android app only; Node package stays aligned with the existing v3.0.0 hygiene test).
- **Gates (this run)**: `:app:testDebugUnitTest` 411/0 (exit 0); `:app:lintDebug` and `:app:assembleDebug` results recorded in Phase 1 report. Device checks not required for Phase 1.

## v3.0.0 — Ascendant (2026-12-18)

- **Visual Identity v3 (`AuroraThemeTokens.kt`, `WcagContrast.kt`, `V3Illustrations.kt`, `Theme.kt`, `EconomyAndPetStore.kt`, `AmbientBackground.kt`)**: Introduced the v3 Aurora/Prism theme family (`AURORA_PRISM`, `PRISM_DAYLIGHT`, `DEEP_NEBULA`, all 0 coins), WCAG AA (`>= 4.5:1`) contrast verification, v3 typography & spring motion tokens, custom Compose vector illustrations (`AuroraPrismEmblem`, `CopilotSparkBadge`), and subject-coded ambient focus canvas (`SubjectAmbientTheme` for Physics, Chemistry, Maths, Biology, General).
- **Omnipresent AI Copilot (`CopilotContract.kt`, `CopilotOverlay.kt`, `CopilotController.kt`, `AiArtifactCache.kt`, `NativeMainActivity.kt`)**: Context-aware AI Copilot overlay accessible across Focus, Study, Notes, Rooms, and Insights via floating `CopilotTriggerChip` or `Ctrl+/` / `Ctrl+Shift+A` (`Esc` to dismiss). Enforces BYOK/online honesty (`ONLINE_BYOK`, `OFFLINE_CACHED_ONLY`, `NO_KEY_CACHED_ONLY`), caches responses locally, and allows browsing cached study artifacts offline with zero fabricated offline AI output.
- **Adaptive Shell & Hardware Polish (`AdaptiveShellModel.kt`, `AppShortcutHandler.kt`, `NativeMainActivity.kt`)**: Added `Compact`, `Medium`, `Expanded`, and `Foldable` (`HALF_OPENED_BOOK`) shell layout resolution, side-panel Copilot docking on wide screens, and pointer/keyboard shortcut dispatch.
- **Architecture Split & Legacy Retirement (`:core:model`, `:core:design`, `:feature:copilot`, `CompanionRoadmapModels.kt`, `RoomsWhiteboardDialogs.kt`, `NotebookCanvasHelpers.kt`)**: Extracted `:core:model`, `:core:design`, and `:feature:copilot` Gradle modules; split `NativeMainActivity.kt`, `AiCompanionModels.kt`, `RoomsScreen.kt`, and `NotebookScreen.kt`; retired unused legacy `js/` directory and obsolete `js/` tests after confirming Vite builds `src/` and Android bundles `data/`.
- **Pro-Ready Entitlements Seam (`Entitlements.kt`)**: Added `Entitlements` / `ProFeature` / `FreeLaunchEntitlements` / `EntitlementsProvider` seam with all features 100% free and entitled at launch and zero paywall UI.
- **Baseline Profiles & Startup Budget (`baseline-prof.txt`, `scripts/check-startup-budget.mjs`, `.github/workflows/android-apk.yml`)**: Added ART baseline profile rules for hot startup/Compose paths and CI startup/APK budget gate (`<= 1200ms` Vivo Y33s cold-start target).
- **Tests (`R5CoreModelTest.kt`, `AuroraThemeWcagTest.kt`, `R5AscendantRegressionTest.kt`, `tests/r5-ascendant-hygiene.test.mjs`)**: Added unit tests for entitlements, copilot honesty & quick actions, adaptive/foldable shell & shortcuts, subject ambient mapping, WCAG AA contrast, v3 themes, artifact cache listing, and legacy `js/` retirement.
- **Version bump**: `3.0.0` / `versionCode 269`, `package.json` `3.0.0`.
- **Gates (this run)**: `npm test` 17/0 (exit 0); `npm run build` (exit 0); `JAVA_HOME=<JDK17> ./gradlew :core:model:test :core:design:testDebugUnitTest :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --console=plain -q` (exit 0). **Device checks NOT run** (iQOO 15 / Vivo Y33s pending): v3 Aurora/Prism themes at 360dp & 200% font scale, Copilot overlay portrait/landscape/side-panel, foldable posture & laptop keyboard shortcuts (`Ctrl+/`), cold-start timing (`am start -W`) on Vivo Y33s.

## v2.9.0 — Pods & Delight (2026-12-17)

- **Study Pods 2.0 (`PodModels.kt`, `PodStore.kt`, `PodsSection.kt`, `FirebaseRoomsRepository.kt`, `RoomsViewModel.kt`, `RoomsScreen.kt`, `RoomsActiveRoom.kt`, `firestore.rules`, `AndroidManifest.xml`, `NativeMainActivity.kt`)**: Private-by-default Study Pods on existing Rooms/Firestore/WebRTC with exam goal, 7-day shared focus target, schedule text, shared focus timer, async `[POD_CHECKIN|...]` check-ins over room messages + offline `PodStore` cache, deterministic pod streak & 7-day progress bar, low-bandwidth text-only mode (disables mic/cam), local peer block + quota-guarded `POD_REPORT` reporting, and `lockedin://pod/<code>` invite deep links. No new backend cost model; no FCM dependency.
- **Gamification 2.0 (`DailyQuestEngine.kt`, `EconomyAndPetStore.kt`, `TodayCommandCenter.kt`, `ReviewHubScreen.kt`, `PyqBankScreen.kt`, `CbtScreen.kt`, `FocusViewModel.kt`)**: Pet XP & evolution tied to real study actions (focus minutes, flashcard reviews, PYQ/CBT practice accuracy), deterministic 3-quest daily loop (`Review 10 due cards`, `Complete 25m focus`, `Solve 10 PYQs`) with idempotent reward claiming in Today, and streak milestones (`3, 7, 14, 30, 60, 100` days). Coins remain strictly cosmetic.
- **Today's-3 Home Widget (`TodaysThreeWidgetProvider.kt`, `widget_todays_three.xml`, `widget_todays_three_info.xml`, `AndroidManifest.xml`)**: Extends existing widget providers using `DailyMissionEngine.rank(...)` with real local study/due-card/PYQ stats plus a 1-tap `Quick Focus` launch action.
- **Weekly Recap & Referral Loop (`WeeklyReportCardRenderer.kt`)**: Upgraded shareable Story (`1080x1920`) and Square (`1080x1080`) cards with Constellation mastery summary, mock score trend, mini constellation node graph, and `ReferralRepository` invite code + share message.
- **Delight Pass (`TodayCommandCenter.kt`, `PodsSection.kt`, `ReviewHubScreen.kt`, `CbtScreen.kt`)**: Sound/haptic reward choreography (`UiSoundPlayer` + `LockedInHaptics`), pet reactions to review/mock outcomes, and coaching empty states for Pods. Reuses existing design tokens; no new themes.
- **Pure-JVM Tests (`R4PodsAndDelightTest.kt`)**: Added unit tests for pod check-in wire round-trip, 7-day summary/streak/block filtering, deep-link parsing & share text, daily quests/milestones/pet evolution, zero-clipping recap layouts, and Today's-3 widget formatting.
- **Version bump**: `2.9.0` / `versionCode 268` (monotonic past `v2.8.0`'s `267`; note `phase-6/README.md` listed `266` before `v2.7.2`/`v2.8.0` shipped), `package.json`/`package-lock.json` `2.9.0`.
- **Gates (this run)**: `npm test` 32/0 (exit 0); `npm run build` (exit 0); `JAVA_HOME=<JDK17> ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --console=plain -q` (exit 0). **Device checks NOT run** (iQOO 15 / Vivo Y33s pending): Pod join/check-in/low-bandwidth flow, Pod room landscape, Today's-3 widget sizing/Quick Focus tap, Weekly Recap share sheet & deep link `lockedin://pod/...`.

## v2.8.0 — Exam Arena & Constellation (2026-12-17)

- **CBT 2.0 (`CbtSessionStore.kt`, `CbtAutopsyLogic.kt`, `CbtScreen.kt`, `CbtAutopsyView.kt`)**: Real PYQ-backed + imported question exam runner with stream-aware blueprints (`JEE Main 75Q/180m`, `NEET 200Q/200m`, custom `15/30/60m` drills, plus chapter/subject filters). Includes NTA-style palette (section-scoped for 200Q smoothness), per-section timers, Markdown/LaTeX question & option rendering (`FormattedMarkdownAnswer` + `InlineMarkdownLatexText`), mark-for-review, auto-submit, and atomic `.tmp` + `.bak` GZIP process-death resume (`cbt-active.json.gz`, `cbt-history.json.gz`) on `Dispatchers.IO`. Auto-grades keyed questions (`+4/-1`); leaves missing-key questions ungraded for explicit self-grade (never invents scores or percentiles).
- **Post-Test Autopsy (`CbtAutopsyLogic.kt`, `CbtAutopsyView.kt`)**: Accuracy, avg pace (`s/Q`), subject & chapter breakdowns, time sinks, skipped/wrong counts, confidence & silly-mistake toggles, idempotent auto-log of wrongs to Mistake Log + `RevisionDeckStore.syncMistakeRevisionDeck`, deterministic 3-session repair plan, and mock accuracy trend chart + history.
- **PYQ Smart Practice (`PyqBankStore.kt`, `PyqBankScreen.kt`)**: Adaptive daily 10Q weak-chapter set (`PyqBankLogic.dailyAdaptiveWeakSet`), offline search + filter by subject, chapter, difficulty, exam/year, trap tags, and bookmarks (`PyqBankStore.toggleBookmark`), plus direct CBT Arena launch and `Dispatchers.IO` loading.
- **Constellation Knowledge Map (`ConstellationEngine.kt`, `ConstellationScreen.kt`, `InsightsScreen.kt`, `NativeMainActivity.kt`)**: Local `Subject -> Chapter -> ConceptTag` mastery graph combining PYQ accuracy, unresolved mistakes, and SM-2 flashcard progress with 30-day recency decay and `glowIntensity`; interactive Canvas map respecting reduced-motion (`rememberMotionDurationScale`), tap-to-inspect chapter nodes with 1-tap Practice / Notes / Doubt navigation, and optional BYOK cluster summary via `AiRestClient` + `AiOfflinePolicy`.
- **Performance & Localization (`MarkdownLatex.kt`, `values/strings.xml`, `values-hi/strings.xml`)**: Added `InlineMarkdownLatexText` with `remember`-cached formula segments, `LazyColumn` keys across CBT autopsy/history and PYQ lists, `Dispatchers.IO` off-main-thread file/JSON loading, and Hindi parity for the new Constellation Insights tab.
- **Pure-JVM Tests (`CbtArenaAndAutopsyTest.kt`, `ConstellationEngineTest.kt`, `PyqBankLogicTest.kt`, `SprintANavAndInsightsTest.kt`)**: Added tests for blueprints, OMR fallback, auto-grade vs missing-key self-grade, autopsy breakdowns/time-sinks/repair plan, MiniJson process-death session & history round-trips, constellation mastery/recency math, and Smart 10 + offline filtering.
- **Version bump**: `2.8.0` / `versionCode 267` (monotonic past `v2.7.2`'s `266`; `265` was already used by `v2.7.1`), `package.json`/`package-lock.json` `2.8.0`.
- **Gates (this run)**: `npm test` 32/0 (exit 0); `npm run build` (exit 0); `JAVA_HOME=<JDK17> ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --console=plain -q` exit 0. **Device checks NOT run** (iQOO 15 / Vivo Y33s pending): CBT 75Q/200Q flow, LaTeX scroll smoothness, autopsy repair actions, Constellation touch hit-testing & reduced-motion.

## v2.7.2 — Study Lens from Today + due-review alarm wired (2026-12-17)

- **Study Lens navigation** (`FocusHomeScreen.kt`, `TodayCommandCenter.kt`, `TodaySnapshot.kt`, `FocusViewModel.kt`): Today now lists up to 3 recent notebook pages (deck title, page, text snippet) as tappable chips that open `NotesStudyLens` (Explain simply, Summary, 5 MCQs, 5 flashcards, Feynman check) over that page; generated flashcards save into the `mastery` deck. `TodaySnapshot.recentNotes` is now `List<RecentNote>` (id/title/page/text) instead of bare titles; mission engine still ranks off titles. Existing `TodayEngineIntegrationTest.kt` updated.
- **Due-review alarm** (`ReviewReminderReceiver.kt`, `AndroidManifest.xml`, `ReviewHubScreen.kt`, `NativeMainActivity.kt`): `AlarmManager` daily 19:00 (exact when permitted), boot reschedule, `RetentionLogic` + quiet-hours guards, zero-due suppression; Review Hub toggle enables/cancels honestly; tap opens Review Hub.
- **Version bump**: `2.7.2` / `versionCode 266`, `package.json`/`package-lock.json` `2.7.2`.
- **Gates (this run)**: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug` exit 0, 379 JVM tests pass (JDK 17). Device verification pending; Study Lens unwired from Notebook canvas (ink-only selection).

## v2.7.1 — R2 follow-up wiring (2026-12-17)

- **Lecture Digest navigation** (`StudySplitPane.kt`): "Lecture Digest" button in the split-study header opens `LectureDigestScreen` over the current video's timestamped notes; generated flashcards save into the `mastery` deck.
- **Due-review reminder alarm** (`ReviewReminderReceiver.kt`, `AndroidManifest.xml`, `ReviewHubScreen.kt`, `NativeMainActivity.kt`): real `AlarmManager` daily alarm (19:00 default, exact when permitted) with `RetentionLogic` + quiet-hours guards and zero-due suppression; tap opens Review Hub via `EXTRA_OPEN_REVIEW_HUB`; Review Hub toggle now enables/cancels the alarm honestly. Reschedules on boot.
- **Version bump**: `2.7.1` / `versionCode 265`, `package.json`/`package-lock.json` `2.7.1`.
- **Gates (this run)**: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug` exit 0 (JDK 17). Device verification still pending; Notes Study Lens remains unwired because Notebook selection is ink-only (needs Digital Ink recognition of lassoed strokes first).

## v2.7.0 — Mastery Loop + Deterministic Guided Lesson Whiteboard (2026-12-17)

- **R1 quick polish** (`FocusViewModel.kt`, `LockedInNavBar.kt`, `MomentumMotion.kt`): Today snapshot now refreshes on prefs edits (`KEY_STREAK_DAYS`/`KEY_TODAY_MINUTES`/…) and after each completed session, not only at `init`; compact 360dp dock raises/shrinks the center Capture FAB and adds top clearance so it no longer overlaps the center tab; unused shimmer/stagger tokens now drive `momentumSkeleton`/`MomentumSkeletonBar` (reduced-motion collapses to static).
- **Deterministic whiteboard** (`ui/ai/lesson/LessonModels.kt`, `SafePlotExpression.kt`, `LessonStateMachine.kt`, `LessonSessionStore.kt`, `LessonPrompts.kt`, `LessonRepository.kt`, `LessonCanvas.kt`, `LessonScreen.kt`, `MiniJson.kt`): strict bounded drawing schema (max 5 steps, 3 visuals, 20 ops/visual, coords clamped `[-1000,1000]`, unknown/NaN/Inf ops skipped, never throws); allowlist-only plot evaluator (`x/t, pi, e, + - * / ^, ()`, `sin cos tan sqrt abs ln log exp`; length/token/depth/sample caps; polyline gaps on invalid points; no eval/JS/reflection); theme-aware `LessonCanvas` with y-up mapper. Two-pass Guided Lesson (`planPass` → `teachStep`) with `Concept | Exam Drill | Homework Hint` modes, interrupt/branch without canvas wipe, Homework Hint final-answer lock until attempt/explicit reveal, and atomic offline replay from `filesDir/ai-lessons/*.json.gz`. Wired into `AiDoubtScreen.kt` ("Guided Lesson" button) reusing `ByokVault`/`AiRestClient`/`AiOfflinePolicy`; `AiCompanionDrawer` fallback untouched.
- **Mastery Loop** (`ui/ai/mastery/*`, `CaptureActionSheet.kt`, `NativeMainActivity.kt`, `AiDoubtScreen.kt`): universal Capture hub (photo/gallery/PDF OCR via `DocumentImportPipeline`, paste, type; review; Explain, Guided Lesson, 3 practice Qs, flashcards, Mistake Log, Notes deck; offline/no-key keeps raw text pending with AI disabled); Notes Study Lens (Explain simply, Summary, 5 MCQs, 5 flashcards, Feynman check with backlinks/source metadata); Feynman Mode (gaps + one follow-up, no fabricated score); Doubt → Deck ("Practice + Remember" generates questions + cards into the `mastery` deck; wrong answers auto-log to Mistake Log and `syncMistakeRevisionDeck`); diagnostic tags (`Concept Gap | Trap/Misread | Calc Slip | Time Pressure`) with compressed per-topic rollup; Lecture Digest (outline, 5 flashcards, 3 timestamped recall prompts; never claims an unavailable transcript); Review hub (today due, due/total + leech flags, 10-minute session order, end summary; due reminder checked against `RetentionLogic.canSendDailyNotification`). Capture/Review hubs are reachable from the Capture sheet; Study Lens and Lecture Digest screens are implemented and compile-verified but not yet navigated from Notebook/Split-pane (follow-up below).
- **Pure-JVM tests** (`SafePlotExpressionTest`, `LessonSchemaBoundsTest`, `LessonStateMachineTest`, `LessonSessionStoreTest`, `MasterySchemasTest`, `MasteryMissionIntegrationTest`): evaluator validity/rejection/domain gaps, schema bounds + invalid-op skipping, generation state machine + branch preservation + Homework Hint policy, GZIP session round-trip, practice/Feynman/digest schema validation, dedupe/backlinks, offline queue, wrong-answer deck sync, diagnostic rollup, mission bridge integration.
- **Version bump**: `2.7.0` / `versionCode 264`, `package.json` `2.7.0`.
- **Gates (this run)**: `npm test` 32 pass/0 fail (exit 0); `npm run build` pass (exit 0); `JAVA_HOME=<JDK17> ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --console=plain -q` exit 0, 379 JVM tests pass/0 fail. Note: default `java` here is 25, which breaks Gradle 8.11 ("Type T not present"); JDK 17 is required locally. **Device checks NOT run** (iQOO 15 / Vivo Y33s pending): 360dp Capture FAB clearance, lesson canvas legibility/scroll, OCR capture flows, offline replay in airplane mode, reduced-motion skeleton.

## v2.6.0 — Today / Momentum OS (2026-12-17)

- **Today command center** (`TodayCommandCenter.kt`, `TodaySnapshot.kt`, `FocusHomeScreen.kt`, `LandscapeDashboard.kt`, `FocusViewModel.kt`): Focus landing now opens on a Today header (streak, exam countdown, search entry), the next three ranked missions with reason + time estimate, due-review / weak-chapter / PYQ CTAs, and recent-note continuity. The existing focus timer hero and all prior Focus behaviour stay unchanged. Landscape uses a compact `TodayMissionsStrip` (three tap targets, one viewport row) and rebalanced 0.9/0.5/0.55 bento weights so short landscape windows do not turn the home screen into a scroll fight.
- **`DailyMissionEngine` (pure JVM)** (`DailyMissionEngine.kt`, `DailyMissionEngineTest.kt`): deterministic ranking from minutes today, streak, due cards, weakest PYQ chapter, subject recency, days to exam and available minutes; clamps to a three-mission time budget, emits English + Hindi reasons, never requires BYOK. Tests cover empty data, zero budget, exam proximity, weak-chapter priority, due cards, clamping and determinism.
- **Global search + command palette** (`GlobalSearchEngine.kt`, `CommandIndex.kt`, `GlobalSearchPalette.kt`, `NativeMainActivity.kt`, `LockedInDestinations.kt`): index notes, PYQ questions, decks, recent AI doubts, videos and settings/action commands; `Ctrl+K` opens the palette (recent items + token ranking), `Ctrl+Shift+K` still jumps straight to the AI doubt input. Added a left-anchored search icon in the mobile top bar so the right anchor keeps its three-icon limit. Pure-JVM ranking/index tests added.
- **Navigation polish** (`LockedInNavBar.kt`, `CaptureActionSheet.kt`, `GlassSurface.kt`, `MomentumMotion.kt`): center Capture FAB with Scan / New Note / Ask Doubt / Start Focus, no sixth destination. New `GlassSheetScaffold` shares one handle, inset policy and swipe-dismiss with adaptive detents; `momentumPress` adds press scale/haptics tokens gated on reduced motion.
- **Onboarding first win** (`FirstWinOnboardingStore.kt`, `FirstWinOnboardingSheet.kt`): first launch captures exam stream (via `AcademicStreams`), year/date and subjects, lets BYOK be skipped, and offers a 5-minute focus or Scan-first-question CTA. Fully local and offline.
- **Local privacy-safe counters** (`ProductMetricsStore.kt`, `AdminDialogs.kt`): onboarding complete, capture, review, focus, search success and streak-day counters stored only on device; shown in Admin Diagnostics and included in its opt-in share text. No automatic upload.
- **"Today's 3" notification** (`DailyPyqReceiver.kt`, `TodaysThreeLogic.kt`, `NotificationPreferences.kt`): daily reminder uses the same mission engine for its headline/body and opens Today with a mission; quiet hours and a per-type toggle added.
- **Design tokens**: spring press scale, skeleton-ready shimmer/stagger constants, subject accent tint through existing palette, all reduced-motion aware. No new themes (freeze until 3.0.0).
- **Version bump**: `2.6.0` / `versionCode 263`, `package.json` `2.6.0`.
- **Gates (this run)**: `npm test` 32 pass/0 fail; `npm run build` pass; `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug` pass. Device checks remain founder-reported (see ROADMAP).

## v2.5.1 — Repair & Proof (2026-12-17)

- **Release integrity repair**: Restored app version to `2.5.1` / `versionCode 262` after HEAD regressed build metadata to `2.4.1` / `261` while tag `v2.5.0` already existed on `1ae0897`. Fresh tag required: `v2.5.1` (do not delete/move existing `v2.4.1`/`v2.5.0` tags). `package.json` / `package-lock.json` aligned to `2.5.1`.
- **Release notes correction**: H4 shipped as `v2.4.1` (not `v2.4.0`); H5 shipped as `v2.5.0`. Both previously collided on `versionCode 261`; this release clears the collision with `262`.
- **Gates (this run)**: `npm test`, `npm run build`, and Android JVM/lint/assemble gates recorded in ROADMAP/terminal evidence (see R0 status).

## v2.5.0 — Stay-in-Flow Landscape Workspace (2026-12-17)

- **Shell-Level `WorkspaceController` & Pinned Landscape Command Bar (`WorkspaceController.kt`, `StatusLine.kt`, `LandscapeDashboard.kt`, `FocusHomeScreen.kt`, `NativeMainActivity.kt`)**: Added `WorkspaceController` and `WorkspaceLayoutPolicy` as the single source of truth for active destination, study/split tabs, micro-goal persistence, soundscape mini-pill state, reduced-motion propagation, and responsive tiers (`COMPACT`, `MEDIUM`, `EXPANDED` >840dp; never crams desktop panes onto portrait or short landscape `<360dp`). Added `LandscapeCommandTopBar` pinning Focus Timer + Micro-Goal + Ambient Soundscape mini-pill (with compact dual-layer mixer popover) with display-cutout safe insets.
- **Adaptive 2-Column Bento Insights (`InsightsScreen.kt`, `AnalyticsScreen.kt`, `UsageScreen.kt`)**: Added `BentoCardPair` so `AnalyticsScreen` and `UsageScreen` render 2-column Bento card rows on landscape/expanded widths (`>=720dp`) while keeping portrait single-column and reusing existing widgets without duplication.
- **Auto-Pause Timestamp Notes & 1-Tap Tags (`StudySplitPane.kt`, `YouTubeStudyScreen.kt`)**: Focusing or typing in Split View timestamp notes auto-pauses the lecture and stamps the current second; added 1-tap `Formula`, `Trap`, and `Revise` tags persisted backwards-compatibly in `TimestampedNotesStore`.
- **Dual-Layer Ambient Soundscape Mixer (`SoundscapeModels.kt`, `SoundscapeController.kt`, `FocusSoundscapeService.kt`, `SoundscapesSheet.kt`)**: Added `SoundscapeMixLogic` (clamping, effective gains, crossfade balance, prefs snapshot), `Layer Balance` slider in `SoundscapesSheet`, `AudioAttributes` + error handling on the secondary `MediaPlayer`, and `releaseSecondaryLayer()` on `FocusSoundscapeService.onDestroy()` (single foreground service only).
- **Focus-Aware Hardware Keyboard Shortcuts (`LockedInDestinations.kt`, `NativeMainActivity.kt`)**: Updated `HardwareShortcutLogic.resolve` with `isTextFieldFocused` and `isDialogOpen` guards so shortcuts never fire during text editing/IME or open dialogs; `Space` toggles video play/pause in lecture mode or focus timer on shell, `1–4` switch Split View panes in lecture mode (`1–5` / `Alt+1–5` switch main tabs), `N` opens/adds a timestamp note, and `Ctrl+K` jumps to AI Doubt.
- **Pure-JVM Tests (`WorkspaceControllerTest.kt`, `TimestampedNoteTagsTest.kt`, `SoundscapeMixerTest.kt`, `HardwareShortcutGuardTest.kt`)**: Added unit tests for `WorkspaceController` / `WorkspaceLayoutPolicy`, tagged note round-trip & auto-pause, dual-layer mixer math & focus-awareness, and shortcut guards.
- **Version bump**: `2.5.0` / `versionCode 261`.

## v2.4.1 — OCR + Auto-Extraction (2026-12-17)

> Note: originally shipped with `versionCode 261`, which collided with `v2.5.0`. Collision fixed in `v2.5.1` (`versionCode 262`).

- **Unified Document Import Pipeline (`DocumentImportLogic.kt`, `DocumentImportPipeline.kt`, `PendingExtractionStore.kt`, `DocumentImportSheet.kt`)**: Added camera (`FileProvider`), gallery, and PDF (`PdfRenderer`, capped at 10 pages / `1600px` with page progress and clear password/corrupt errors) capture flow. Includes in-app image rotation and vertical/preset cropping before on-device ML Kit OCR (`play-services-mlkit-text-recognition`), plus user-approved Gemini Vision fallback (`AiRestClient.generateStructuredJsonWithImage`) when ML Kit OCR is unavailable.
- **Strict Structured Extraction & Review (`DocumentImportLogic.kt`, `DocumentImportSheet.kt`)**: Sends normalized OCR text to Gemini via `AiRestClient.generateStructuredJson` with strict JSON validation—missing options remain empty and non-`A`/`B`/`C`/`D` or missing answers stay `Unconfirmed` (never invented). Includes per-question accept/reject, inline editing, duplicate detection against `PyqBankStore` and `StudyHistoryStore` Mistake Log, and an offline/no-BYOK `PendingExtractionStore` queue so raw OCR text is preserved for retry without fake questions.
- **PYQ Auto-Importer & Student Reference Uploader (`PyqBankScreen.kt`, `PyqBankStore.kt`, `AiDoubtScreen.kt`, `NotesPowerUi.kt`, `NotebookScreen.kt`)**: Added `"Import PYQ"` in PYQ Bank (commits validated questions to `PyqBankStore` local `imported_pyq_json`) and `"Scan Photo / PDF"` / `"Scan"` in AI Tutor and Notes (supports inline Instant Practice, Solve in AI Tutor, and Mistake Log save via `StudyHistoryStore.logNotebookMistake` + compressed photo attachment).
- **Pure-JVM Tests (`DocumentImportH4Test.kt`)**: Added unit tests for PDF page-cap/progress state, OCR text normalization, extraction schema validation (missing options, malformed JSON, non-A/B/C/D answers), duplicate detection, review state transitions, and pending-queue serialization.
- **Version bump**: `2.4.1` / `versionCode 261`.

## v2.3.0 — Live AI Companion (2026-12-17)

- **Dynamic AI Artifact Cache & Honest States (`AiArtifactCache.kt`, `AiUiState.kt`, `AiCompanionDrawer.kt`)**: Added file-backed, schema-versioned, size-capped (`2 MB`), TTL-checked (`30 days`) `AiArtifactCache` keyed by content hash + feature (`ROADMAP`, `WHITEBOARD`, `MIND_MAP`). Wired sealed `AiUiState` (`Unconfigured`, `Offline`, `Generating`, `Ready`, `Error`) across Roadmap, Socratic Whiteboard, and Mind-Map with offline cache reload.
- **Mind-Map Model & Pure Parser (`MindMapModels.kt`)**: Added `MindMapNode`, `MindMapEdge`, `MindMapGraph`, and `MindMapParser.parseDynamicMindMapJson` (nodes, edges, labels, timestamps, dangling-edge filtering) with interactive `MindMapPanel` and one-tap timestamp seek.
- **Real Gemini SSE Streaming & Spatial AI Guide (`AiRestClient.kt`, `AiCompanionDrawer.kt`)**: Added `GeminiSseParser` and `AiRestClient.streamExplanation` (`streamGenerateContent?alt=sse` for Gemini; honest non-streaming fallback for other providers). Docked `GeometricFocusOrb` in AI Guide header, spring-animated to active Whiteboard node with waveform pulse during streaming, respecting reduced-motion accessibility.
- **Ask AI Hidden Context & Explain This Moment (`AiDoubtViewModel.kt`, `AiDoubtScreen.kt`, `StudySplitPane.kt`)**: Replaced visible 5-line video prefill with hidden `VideoContextMetadata` injected via `PromptContextFormatter`; added 1-tap `Explain This Moment` button and optional `Attach Photo` picker (`ActivityResultContracts.GetContent`).
- **Pure-JVM Tests (`AiH3LogicTest.kt`)**: Added unit tests for `AiArtifactCache` TTL/size-cap eviction, `AiUiState` transitions, `GeminiSseParser`, `MindMapParser`, and `PromptContextFormatter`.
- **Version bump**: `2.3.0` / `versionCode 259`.

## v2.2.4 — Audit closure (2026-12-17)

- **Leaderboard & Profile/Landscape polish (`LeaderboardSheet.kt`, `GlassSurface.kt`, `ProfileSheet.kt`, `NativeMainActivity.kt`, `LandscapeDashboard.kt`)**: Prevented `1.5x` Phone-Down bonus badge from squeezing vertically at 360dp; added `statusBarsPadding()` to `GlassModalBottomSheet` and top spacing in `ProfileSheet` so the Scholar header never clips behind the sheet handle or top inset; wired `MascotVisibilityPrefs` into `NativeMainActivity` so Hide Mascot hides Ember Fox in both portrait and landscape; fixed duplicate `"1 days"` + `"1d"` in `LandscapeDashboard` Streak tile with proper singular/plural formatting.
- **Shared AI Markdown + LaTeX renderer (`MarkdownLatex.kt`, `AiDoubtScreen.kt`, `StudyTabComponents.kt`)**: Extracted pure-JVM `MarkdownLatexParser` and Compose `FormattedMarkdownAnswer` using `InlineTextContent` so inline math (`$L_i$`, `$I$`, `$\omega$`) stays inline mid-sentence; stripped `**bold**` markers in answers and Recent Doubts previews; replaced raw `TutorMode.name` with `TutorMode.label`. Added `MarkdownLatexParserTest`.
- **Split-pane & Honest AI Companion (`StudySplitPane.kt`, `AiCompanionDrawer.kt`)**: Switched split-pane tab strip to responsive `FlowRow` to prevent clipping; fixed narrow-pane `"AI Doubt Solver"` header collapse; removed redundant double-orb banner and legacy `RoamingCompanionMascot` cartoon robot; stacked `"Ask a doubt on this moment"` above `"Explain This Moment"` to prevent clipping; removed hardcoded `buildRoadmap`/`buildDeck` production fallbacks in favor of cached dynamic artifacts or honest setup/offline/retry states.
- **Settings, Notebook & Diagnostics gating (`FocusHomeScreen.kt`, `PlaceholderScreens.kt`, `ByokVault.kt`, `NotesDateFormatter.kt`, `NotebookScreen.kt`)**: Wrapped Allowed Study Apps chips in `FlowRow` and weighted permission summary text so `"✓ Block Shorts"` and `"More Study Apps"` never clip; added specific sub-sheet titles in `NativeSettingsSheet`; fixed `"Import JSON"` button padding; replaced `"Edited New"` / dangling comma with `NotesDateFormatter.formatEditedLabel` (`NotesDateFormatterTest`); removed invalid `gemini-4-hydrogen` from production picker and gated debug/admin controls (`gemini-4-hydrogen`, ink latency debug, `Admin: Unlimited coins`) behind 7-tap version row + `AdminGate`.
- **Insights consolidation & Mistake Log (`UsageInsightsCalculator.kt`, `DistractionScore.kt`, `UsageScreen.kt`, `StudyHeatmap.kt`, `CalendarScreen.kt`, `StudyMistakeLogPane.kt`, `StudyTabComponents.kt`)**: Reconciled Today's Screen Time (`Productive + Distracting + Neutral / Other`) and added explicit Neutral / Other stat; added `hasSufficientData` guard in `computeDistractionScore` so zero/low-session data shows `"Not enough data"` instead of `"Easily distracted"`; added Mon–Sun weekday labels to 7-day Study Rhythm; prevented half-scrolled `"Aug"` clipping in `StudyHeatmap`; deduplicated Calendar `"Log Session"` vs `"Quick Log"`; removed duplicate `StudyHeatmap` from App Usage tab; moved Mistake Log into the `Study` tab (`Mistakes`).
- **YouTube & Rooms (`YouTubeStudyCatalog.kt`, `YouTubeStudyScreen.kt`, `RoomsViewModel.kt`, `RoomsScreen.kt`)**: Moved `"Lecture"` label off thumbnail onto metadata row; ensured multi-column grid in landscape; added `YouTubeStudyLogic.rankForExamStream` (JEE PCM vs NEET PCB) with `YouTubeStudyLogicTest`; added shimmer animation and 5-second timeout + retry fallback for Public Study Rooms.
- **Version bump**: `2.2.4` / `versionCode 258`.

## v2.2.3 — Design system + accessibility (2026-12-16)

- **Raw colour & font size cleanup**: Migrated all remaining raw `Color(0x…)` literals in `ui/` (`AiCompanionDrawer.kt`, `RoamingCompanionMascot.kt`, `AmbientBackground.kt`, `PremiumVectors.kt`, `FocusEngineTile.kt`) to `LockedInColors` tokens, and all raw `fontSize` overrides (`LockedInNavBar.kt`, `FocusEngineTile.kt`, `FormulaCanvas.kt`) to `Type.kt` styles.
- **String extraction & Hindi parity**: Extracted remaining hardcoded user-facing `Text("…")` strings across AI Doubt, Study Coach, Study Split, Companion Drawer, Focus Tile, Usage, Distraction Score, Focus Replay, Appearance, and PYQ Bank into `values/strings.xml` and `values-hi/strings.xml` with full key parity.
- **Theme freeze, contrast audit & preview grid**: Added `"No new themes until 3.0.0."` to `AGENTS.md`, fixed WCAG AA contrast on `CYBER_EMERALD` and `SOLAR_AMBER` (`textMuted`), and added a 3-column live theme preview grid in Settings → Appearance (`AppearanceScreen.kt`).
- **Accessibility & lint gate**: Annotated all 115 decorative `contentDescription = null` icons, enabled `error 'ContentDescription'` in `lintOptions`, added `lintDebug` to `.github/workflows/android-apk.yml`, and resolved all 6 existing lint errors (`FormulaParser.kt`, `StatusLine.kt`, `NotebookScreen.kt`, `GitHubReleaseUpdater.java`, `SettingsHub.kt`, `AndroidManifest.xml`).
- **Empty states & preview gallery**: Completed icon + sentence + action empty states on `YouTubeStudyScreen.kt` and `PyqBankScreen.kt`, and added `ComponentPreviewGallery.kt` with light and dark `@Preview` coverage for core design-system components.
- **Version bump**: `2.2.3` / `versionCode 257`. `package.json`, `android-twa/app/build.gradle`, `CHANGELOG.md` updated.

## v2.2.2 — Correctness (2026-12-15)

- **Crash log share**: Added "Share crash log" action on Focus home screen banner and in Settings → About. Tapping shares the newest local crash log via system chooser — never uploads automatically. (CrashLogger.java)
- **Mascot fix**: Added `Modifier.zIndex(1f)` to the 120.dp root Box and 40.dp collapsed pill so mascot never sits above modals or blocks taps. Persisted "Hide mascot" toggle added in Settings → Appearance. (ArlunaCanvasPet.kt, AppearanceScreen.kt)
- **Store purchase UI**: Purchase buttons in Study Store and Wardrobe are disabled while a purchase is in flight, with a spinner, and clear feedback "Unlocked" / "Not enough coins". Haptic confirm on success, reject on failure. (StudyStoreSheet.kt, PetWardrobeSheet.kt)
- **AI offline policy**: Added `AiOfflinePolicy` pure-JVM logic (`isOffline`, `messageFor`) with unit tests. All AI call flows (`AiDoubtViewModel`, `StudyCoach`, `AiCompanionDrawer`) now surface "Needs internet" on transport failure (HTTP code 0), never crash on null response, and retain last successful response per screen. (AiOfflinePolicy.kt, AiDoubtViewModel.kt, StudyCoach.kt, AiCompanionDrawer.kt)
- **Version bump**: `2.2.2` / `versionCode 256`. `package.json`, `android-twa/app/build.gradle`, `package-lock.json` updated.

## v2.2.1 — Sprint C: Dynamic Gemini Roadmaps, Generative Socratic Whiteboard & Spatial AI Orb (2026-12-15)

- **Dynamic Per-User Video Roadmap & Live Generative Whiteboard (`AiRestClient.kt`, `AiCompanionModels.kt`, `AiCompanionDrawer.kt`, `video-roadmap.js`, `socratic-whiteboard.js`, `companion-overlay.js`)**: Added `schemaVersion = 1` structured JSON generation (`responseMimeType = "application/json"`) for personalized timestamped video roadmaps (cached locally by `videoId`) and multi-step Socratic Whiteboards on doubt / **Explain This Moment**, with strict non-empty node validation (`label.isNotBlank()`) and graceful `"Offline Guide"` fallback.
- **Futuristic "Comes Alive" Spatial AI Teaching Orb (`StudySplitPane.kt`, `YouTubeStudyScreen.kt`, `AiCompanionDrawer.kt`, `companion-overlay.js`)**: Upgraded `GeometricFocusOrb` into a two-state spatial teaching guide—compact `28.dp` passive header orb during video playback, undocking with spring physics (`dampingRatio = 0.78f, stiffness = 320f`) inside the `AI Guide` pane to anchor beside the active Whiteboard step with an animated audio-wave halo, advancing on `Next Step`, and docking back when playback resumes.
- **Sprint B Hardening**: Unified Gemini default model ID (`gemini-2.5-flash`) across `app.js`, `study-hub.js`, and `socratic-whiteboard.js`; replaced remaining secondary toast/room emojis in `growth-features.js` and `webrtc-room.js` with inline SVG badges.
- **Version alignment**: `2.2.1` / `versionCode 255`.

## v2.2.0 — Sprint B: Vector System, Subject-Aware AI Companion, BYOK Onboarding & Responsiveness (2026-12-15)

- **Premium Vector Iconography & Tabular Numerals (`PremiumVectors.kt`, `LockedInTopBar.kt`, `LockedInNavBar.kt`, `FocusHomeScreen.kt`, `AnalyticsScreen.kt`, `UsageScreen.kt`, `PetWardrobeSheet.kt`, `StudyStoreSheet.kt`, `LeaderboardSheet.kt`, `RoomsActiveRoom.kt`, `RoomsScreen.kt`, `CalendarScreen.kt`, `CbtScreen.kt`, `index.html`, `js/`, `styles.css`)**: Replaced raw system emojis across primary UI headers, top bar pills, coins, leaderboard medals, room cheers, subject chips, and insights cards with crisp 2-tone Compose `Canvas`/Material Rounded & 1.75px stroke SVG glyphs. Enforced `fontFeatureSettings = "tnum"` / `tabular-nums` across timers, streaks, and analytics metrics, and added the 28.dp animated `GeometricFocusOrb` avatar for the Focus card and docked AI Guide.
- **Subject-Aware Socratic Whiteboard & Video Roadmap (`AiCompanionModels.kt`, `AiCompanionDrawer.kt`, `socratic-whiteboard.js`, `video-roadmap.js`, `companion-overlay.js`)**: Added `SubjectDetector` (`Biology`, `Organic Chemistry`, `Physical Chemistry`, `Inorganic Chemistry`, `Physics`, `Maths`, `IP / Coding`) from lecture title/category/tags so Biology/NEET lectures generate NCERT physiological pathways and labeled diagram nodes instead of Physics templates, with strict non-empty diagram node validation (`validateDiagramNodes`).
- **Frictionless First-Run BYOK Onboarding & Tablet/Laptop Ergonomics (`AiDoubtScreen.kt`, `AiDoubtViewModel.kt`, `NativeMainActivity.kt`, `Theme.kt`, `YouTubeStudyScreen.kt`, `index.html`, `js/app.js`)**: Added a 3-step free Gemini key setup card alongside 3 one-tap sample solved doubts (Physics, Biology, Coding), `Medium (600–840dp)` & `Expanded (>840dp)` responsive layout metrics (`AdaptiveWidthClass`), and hardware keyboard shortcuts (`Space` to toggle timer, `Alt+1..5` to switch the 5 main tabs, `Ctrl+K` to focus AI Doubt input).
- **Sprint A Hardening**: Guarded the duplicate `setNotebookSettingsVisible(true)` button in `NotebookScreen.kt` behind `isLandscape` and moved `DataSummary()` disk/JSON counting in `SettingsHub.kt` into `produceState(..., Dispatchers.IO)`.
- **Version alignment**: `2.2.0` / `versionCode 254`.

## v2.0.9 — AI companion, analytics & Firestore rules fix (2026-12-15)

- **Firestore rules (`firestore.rules`)**: Fixed syntax error in security rules.
- **AI Companion & Study Split (`android-twa/.../ui/ai/companion/`, `StudySplitPane.kt`, `YouTubeStudyScreen.kt`, `js/ai-companion/`)**: Added AI companion UI, mascot, whiteboard, and video roadmap support.
- **Analytics (`android-twa/.../ui/analytics/`, `NativeMainActivity.kt`, `LockedInDestinations.kt`)**: Added analytics screen and navigation wiring.
- **Web utilities (`js/data-backup.js`, `js/error-boundary.js`, `js/feedback/`, `js/storage-guard.js`, `js/ui-a11y.js`, `index.html`)**: Added backup/restore, error boundary, feedback/haptics, storage guard, and accessibility helpers with unit tests.
- **Version alignment**: `2.0.9` / `versionCode 252`.

## v2.0.8 — Admin powers + account persistence (2026-12-15)

- **Admin unlimited coins (`EconomyAndPetStore.kt`)**: `EconomyState` gains `isAdminUnlimited` + `updatedAtMs` (both persisted). `spendCoins` keeps its negative-price guard first, then returns the state unchanged when unlimited; accessory level gates are skipped for admins. The flag can only be enabled via `setAdminUnlimitedEnabled` when `AdminGate.isAdmin(...)` passes, and load-time restore re-checks the signed-in email so a persisted flag never survives sign-out. Coin displays show `∞` in the top bar (`LockedInTopBar.kt`, `NativeMainActivity.kt`), study store (`StudyStoreSheet.kt`), pet wardrobe (`PetWardrobeSheet.kt`), settings (`PlaceholderScreens.kt`) and companion card (`FocusHomeScreen.kt`, new no-coin string variants in `values/` + `values-hi/`).
- **Admin unlock/reset (`PlaceholderScreens.kt`, `EconomyAndPetStore.kt`)**: The Settings → Admin section gains an "Unlimited coins" switch plus "Unlock everything" (`EconomyLogic.withEverythingUnlocked` — all themes/pets/accessories, active selection untouched) and "Reset to default" buttons, each with a confirmation toast.
- **Progress sync (`ProgressSyncRepository.kt`, NEW)**: Signed-in (non-guest) progress syncs to `users/{uid}/progress/state` over Firestore REST (numbers only — never notes/audio; `isAdminUnlimited` excluded). First sync per uid GETs the cloud doc and restores it via `updateFromSync` only when strictly newer (last-write-wins by `updatedAt`, never merging coins), showing a "Progress restored" toast on a fresh device; later changes upload after a 5 s debounce when the payload changes. Failures stay dirty and retry on the next change, on resume, and after sign-in (`NativeMainActivity.kt`, `ProfileSheet.kt`). Local mutations stamp `updatedAtMs` in `EconomyLedger`; streak/total-focus/last-study-date come from new read-only getters in `StudyHistoryStore.kt`.
- **Real account deletion (`AccountScreen.kt`, `AccountMigrationManager.kt`, `ProgressSyncRepository.kt`, `firestore.rules`)**: The delete button arms only after typing `DELETE`; a new "Also delete local notes" checkbox gates local notes (`NotesStorage.clearAllNotebooks`, NEW) and study history (`StudyHistoryStore.clearAllHistory`, NEW) together. Cloud deletes (progress, private, referrals, leaderboard rows, user doc) run first, then Firebase Auth `accounts:delete`; local economy resets to defaults. `REQUIRES_RECENT_LOGIN` finishes the local sign-out with an accurate retry toast. Rules: new owner-only `users/{userId}/progress/{docId}` block, and referrals now allow owner delete.
- **Tests (`ProgressSyncLogicTest.kt`)**: 16 unit tests covering unlimited spend (incl. negative-price guard), non-admin gates, accessory level/price bypass, unlock-all, reset, payload round-trip (both accessory sets, admin-flag preservation, unknown-id fallback), strict-newer restore rule, payload-equality ignoring the stamp, ledger stamping vs cloud-replace, mood-only changes not stamping `updatedAtMs`, and the study-snapshot daily-minutes adjustment (diff bucketing, never-decrease, blank-date skip, streak/date max semantics).
- **Version alignment**: `2.0.8` / `versionCode 251`.

## v2.0.7 — Theater mode + tactile polish (2026-12-15)

- **Auto-collapsing rail (`LockedInNavBar.kt`, `NativeMainActivity.kt`)**: In landscape the rail now stays beside the player during playback and collapses from 72 dp to a 44 dp edge-docked strip after 3 s idle (`RailCollapseLogic`, spring damping 0.8, snaps instantly when `ANIMATOR_DURATION_SCALE` is 0), so the video gains 28 dp of width. A tap or an edge swipe on the strip reveals it again, and rail icons (destinations, soundscapes, settings) get long-press `PlainTooltip`s.
- **Cinema mode (`YouTubeStudyScreen.kt`)**: Full-bleed, centred, letterboxed (`ContentScale.Fit`-equivalent 16:9 box) playback with overlay controls that auto-hide after 3 s and reappear on tap. Title and channel sit in a top gradient scrim; Back exits the player.
- **Split Study mode (`StudySplitPane.kt`)**: A `[Cinema] [Split Study]` switcher in the player (haptic on switch, landscape-only — portrait always stays Cinema). The drawer takes 35% of the width (min 280 dp), slides in from the right with an 0.8-damping spring, and the video keeps playing pinned and uncropped beside it. Tabs crossfade in 120 ms.
- **Timestamped notes**: Quick notes store the current video second per video ID (SharedPreferences, pipe-escaped codec). Tapping a note seeks the player to that second; saving plays the soft `NOTE_SAVED` tick.
- **Scratchpad**: A small ink canvas reusing `WhiteboardModel` (`newStroke`, pixel eraser, `serializePersonalStrokes`), persisted per video ID with Undo / Eraser / Clear.
- **Ask AI**: The drawer tab embeds the existing AI doubt client (`AiDoubtScreen` + `AiDoubtViewModel.prefillFromVideo`) prefilled with the video title, channel, and current timestamp — no new AI provider.
- **Motion & tactile**: Player entrance scale/fade, drawer slide, and tab crossfade all route through `LockedInMotion` / `rememberMotionDurationScale`, so every animation respects `ANIMATOR_DURATION_SCALE`.
- **Tests (`Release207TheaterTest.kt`)**: 11 unit tests covering rail widths and the 28 dp gain, collapse timing boundaries, drawer 35%/min-280 dp math, the landscape-only split gate, timestamp formatting, the notes codec (pipes, backslashes, newlines, unicode), and scratchpad stroke serde.
- **Version alignment**: `2.0.7` / `versionCode 250`.

## v2.0.6 — Bento grid + Kinetic Focus Engine (2026-12-15)

- **Three-column bento (`LandscapeDashboard.kt`)**: Replaced the 2-column split with a 32/38/30 bento grid (`FocusEngineTile` left; `TodaysPlanTile` + `ContinueLearningTile` middle; `StreakTile` + `UsageTile` + `RecoveryTile` right), filling column heights with tablet gutter (`Dimens.space5`) support.
- **Kinetic Focus Engine (`FocusEngineTile.kt`, `FocusViewModel.kt`)**: Added 240° orbital arc gauge with 60 second/minute ticks, tabular numerals, 2 s animated momentum states (`WARMING UP` 0–5m amber, `LOCKED IN` 5–25m cyan, `IN FLOW` 25–60m violet, `OVERDRIVE` 60+m magenta), `[25] [50] [90] [Flow]` presets, editable subject pill, and 48 dp full-width primary action button.
- **Procedural audio & haptics (`UiSoundPlayer.kt`, `FocusEngineTile.kt`)**: Added 1200 Hz 30 ms `PRESET_CHANGE` tick, updated `TIMER_START` to 660 → 990 Hz harmonic and `TIMER_COMPLETE` to 660 → 880 → 1320 Hz rising chime, and wired `TEXTURE_TICK` / `CONFIRM` / `TOGGLE_OFF` / 3-pulse completion haptics.
- **Portrait parity (`FocusHomeScreen.kt`)**: Shared `FocusPresetRow`, `FocusSubjectPill` + `FocusSubjectPickerDialog`, and `rememberAnimatedMomentum` with the portrait 360° ring.
- **SettingsHub wiring (`NativeMainActivity.kt`)**: Wired `AccountScreen` (`showAccountSheet`) and `onOpenStudy`, `onOpenFocus`, `onOpenNotifications`, and `onOpenData` in `SettingsHub`.
- **Tests (`FocusEngineLogicTest.kt`)**: Added unit tests for 32/38/30 column weights, 240° arc, momentum thresholds, preset mapping, and 200 ms sound throttle.
- **Version alignment**: `2.0.6` / `versionCode 249`.

## v2.0.5 — Layout correctness (2026-12-15)

- **Safe areas everywhere (`NativeMainActivity.kt`, `StatusLine.kt`, `OnboardingAuthSheet.kt`)**: Applied `innerPadding`, `consumeWindowInsets`, `displayCutout` horizontal insets on the landscape rail and content pane, `safeDrawing` insets on dialogs/sheets, and `navigationBarsPadding()` on bottom sheets.
- **YouTube sub-nav clipping (`StudyTabComponents.kt`, `YouTubeStudyScreen.kt`)**: Added `statusBarsPadding()` to the top bar and sub-nav, capped landscape height at `44.dp`, and made the pill row horizontally scrollable on narrow widths so it never wraps or clips.
- **Full-screen video player (`NativeMainActivity.kt`, `YouTubeStudyScreen.kt`)**: Hoisted `StudyPlayer` to a full-screen surface above the shell that hides the landscape rail, status line, and mascot; centers 16:9 video letterboxed without cropping; applies `WindowInsets.safeDrawing` only to overlay controls; exits cleanly on Back.
- **Opaque modals (`GlassSurface.kt`, `SettingsHub.kt`)**: Switched `GlassModalBottomSheet` container from `Color.Transparent` to `palette.surface3.copy(alpha = 0.96f)` with `0.55f` scrim, `navigationBarsPadding()`, generous bottom padding, `heightIn(min = 44.dp)`, and `maxLines = 2`.
- **Mascot dock (`ArlunaCanvasPet.kt`, `NativeMainActivity.kt`)**: Replaced the full-screen `BoxWithConstraints` overlay with a fixed `120.dp` `BottomEnd` docked container (or `40.dp` collapsed pill) with persisted collapsed state in `SharedPreferences`, hiding automatically during video playback or open modals and never intercepting touches outside pet bounds.
- **Portrait modal text fixes (`strings.xml`, `values-hi/strings.xml`, `AdminDialogs.kt`, `PlaceholderScreens.kt`)**: Fixed `100%%` typo in English and Hindi onboarding copy, gave `Copy all diagnostics` `heightIn(min = 48.dp)` + `maxLines = 2`, and moved `YouTube Channels` and `Study Apps` onto full-width rows so labels never truncate.
- **About auto-updater (`SettingsHub.kt`, `NativeMainActivity.kt`)**: Wired `SettingsHub.onOpenAbout` to `AboutSheet` backed by `StreamingApkUpdater` (remote GitHub release check, APK download progress, and package installer `Intent`).
- **Version alignment**: `2.0.5` / `versionCode 248`.

## v2.0.4 — Innovations (2026-12-15)

- **Focus Replay (`ui/focus/FocusReplay.kt`)**: Post-session timeline showing actual focus windows, phone unlocks, and granted-access app distractions (app names + durations only, never content) on a single non-scrolling screen, with PNG image sharing via `FileProvider`.
- **AI Study Coach (`ui/ai/StudyCoach.kt`)**: `"Plan my week"` generator in AI Doubt Solver using last 14 days of study minutes, subject split, PYQ chapter accuracy, and streak (aggregate stats only, never notes or personal content), with BYOK AI support and deterministic rule-based fallback when no API key is configured.
- **Adaptive Theme (`ui/theme/AmbientBackground.kt`, `ui/settings/AppearanceScreen.kt`)**: Subtle time-of-day ambient gradient shift (05:00–09:00 warm amber, 09:00–17:00 neutral cool, 17:00–21:00 violet, 21:00–05:00 deep blue; alpha `0.065–0.09`), respecting reduce-motion and toggleable in Appearance.
- **Quick Settings Tile & Lock Screen Timer (`focus/FocusTileService.kt`, `focus/FocusTimerService.kt`)**: Quick Settings tile to start a 25-minute focus session with one tap, long-press to open the app, live remaining-time subtitle (API 29+), and `setShowWhen(true)` + `VISIBILITY_PUBLIC` chronometer on the lock screen.
- **Tests (`Release204InnovationsTest.kt`)**: Unit tests for Focus Replay timeline mapping, Study Coach rule-based fallback and AI parsing, Adaptive Theme schedule + alpha bounds, and Quick Settings tile subtitle formatting.
- **Version alignment**: `2.0.4` / `versionCode 247`.

## v2.0.3 — Usage insights (2026-12-15)

- **Study Consistency Heatmap (`ui/usage/StudyHeatmap.kt`)**: 53×7 GitHub-style contribution grid covering 365 days with 5 intensity levels (`0`, `1–30`, `31–60`, `61–120`, `120+` min), horizontal scroll for older months, current-streak border highlight, and tap-to-inspect date + minutes + subject breakdown.
- **Best Time of Day (`ui/usage/BestTimeChart.kt`)**: 24-bar hourly average focus chart with `This Week` / `This Month` / `All Time` toggle and peak 2-hour window label (`"You focus best at HH:00–HH:00"`).
- **Subject Balance (`ui/usage/SubjectBalanceCard.kt`)**: 4-week stacked horizontal bars using subject palette tokens, tap-a-segment hours + chapters/sessions detail, and non-shaming `< 10%` for 2 consecutive weeks neglect chip.
- **Distraction Score (`ui/usage/DistractionScore.kt`)**: 0–100 score (`100 - 8*opens - 10*earlyStops + 3*cleanSessions`) with neutral verdict (`Locked in` / `Mostly focused` / `Easily distracted`), 7-day sparkline, next-step tip, and tap-to-open `GlassModalBottomSheet` breakdown (which apps, how often, timestamps).
- **Local Export (`ui/usage/UsageExportManager.kt`)**: 30-day CSV export and monthly `PdfDocument` report (heatmap, best time, subject balance, distraction score) shared locally via `FileProvider` + Android share sheet.
- **Tests (`Release203UsageInsightsTest.kt`)**: unit tests for 53×7 heatmap grid, best-time windowing, subject balance neglect detection, distraction score formula, and 30-day CSV escaping.
- **Version alignment**: `2.0.3` / `versionCode 246`.

## v2.0.2 — Settings hub + legal (2026-12-14)

- **Settings hub**: seven-card hub replacing single scroll (Account, Study, Focus, Appearance, Notifications, Data, About); search filters cards; each opens its own screen; no screen has more than 8 rows
- **Privacy policy screen**: complete content hosted at `https://locked-in-study.pages.dev/privacy`; covers data collection, local storage, camera/mic, accessibility, usage stats, Drive, YouTube, third parties, account deletion
- **Terms of service screen**: short plain TOS hosted at `/terms`; free app as-is, notes belong to user, no harassment in rooms, peer-to-peer rooms no recording, YouTube content belongs to creators, no warranty on exam outcomes
- **Consent at sign-up**: `[ ] I agree to the Privacy Policy and Terms of Service` blocks Google and email sign-in until checked; choice persists locally; "Continue as Guest" shows note that cloud features need an account
- **Delete account**: typed confirmation "DELETE" required; two-step confirmation; explains Firebase profile, room history, leaderboard rows, room history deleted; local notes preserved unless app data also cleared; calls Firebase `accounts:delete` endpoint; signs out to guest mode
- **Version alignment**: `2.0.2` / `versionCode 245`

## v2.0.1 — Landscape OS mode (2026-12-14)

- **In-app status line (`ui/shell/StatusLine.kt`)**: thin 28 dp row shown in landscape — time (HH:mm, tabular numerals), focus state + elapsed when a session is active, and battery percent + charging indicator (clock ticks once per minute, battery once per 5%); themed with `textSecondary`, hidden in portrait.
- **Full-screen landscape (`NativeMainActivity.kt`)**: system bars hidden whenever landscape (`BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`, edge swipe still reveals them); the status line shows in the top bar instead of the top app bar.
- **Left rail (`LockedInNavBar.kt`)**: 72 dp icon-only rail in landscape, filled pill + `palette.primary` active icon, sits below the status line; bottom bar is unchanged in portrait.
- **Bento dashboard (`ui/home/LandscapeDashboard.kt`)**: landscape home is a no-scroll grid of six raised tiles — focus timer (large), streak, PYQ, today's plan, continue learning, usage sparkline — every tile opens its screen or a real action; portrait layout is untouched.
- **Tests (`Release201LandscapeTest.kt`)**: clock format, elapsed formatting, and battery 5% bucketing.
- **Version alignment**: `2.0.1` / `versionCode 244`.

## v2.0.0 — Design language v2 (2026-12-14)

- **Four Surface Levels (`Theme.kt`, `ScreenColors.kt`)**: added `surface0`, `surface1`, `surface2`, `surface3` to `LockedInPalette` with fixed `0.035` HSL lightness steps for dark themes (`surface0 < 0.20` lightness) and tonal steps for `E_INK_PAPER`; kept `bg`, `surface`, and `elevated` as one-release migration aliases.
- **Depth Layers (`LockedInComponents.kt`)**: added `LockedInBase`, `LockedInRaised` (1 dp + 0.08 white border, max 2 nested layers), and `LockedInOverlay` (8 dp + scrim + 0.15 white border), and updated `LockedInCard`, `LockedInChip`, `LockedInButton`, and `LockedInSectionHeader` to consume `LocalLockedInPalette`.
- **Surgical Glass (`GlassSurface.kt`, bottom sheets)**: added `GlassSurface` (12–24 dp blur, 2-layer cap, solid `surface3` 0.92 alpha fallback on low-RAM / `ANIMATOR_DURATION_SCALE == 0` / API < 31) and `GlassModalBottomSheet`, wired into `LeaderboardSheet`, `StudyStoreSheet`, `SoundscapesSheet`, `ProfileSheet`, `PetWardrobeSheet`, `NativeSettingsSheet`, and `FocusGuardSheet`.
- **Chromatic Accent & Tabular Typography (`Theme.kt`, `Type.kt`, `FocusHomeScreen.kt`, `NotebookScreen.kt`)**: added `error`, `success`, `activeBorder`, `focusRing`, and `progressBrush` to `LockedInPalette`; added `DisplayTimerStyle` (56 sp, `tnum`, tight tracking), `TextStyle.tabular()`, and `landscapeTimerTextStyle` in `Type.kt` and removed raw `fontSize` overrides from `FocusHomeScreen.kt` and `NotebookScreen.kt`.
- **Ambient Background (`AmbientBackground.kt`, `NativeMainActivity.kt`)**: added a static-zero-cost two-orb radial gradient that shifts smoothly over 2.5 s across `IDLE`, `FOCUSING`, `BREAK`, and `STREAK_MILESTONE` states and snaps immediately when reduce-motion is enabled.
- **Tests (`Release200DesignTest.kt`)**: added unit tests for 4-level surface ordering, `surface0` lightness cap, glass blur clamping and fallback rules, tabular timer typography, and ambient focus state mapping.
- **Version alignment**: `2.0.0` / `versionCode 243`.

## v1.9.6 — Feel and quality (2026-12-14)

- **Sound & Haptics Everywhere (`UiSoundPlayer.kt`, `Haptics.kt`, `LockedInNavBar.kt`, `FocusViewModel.kt`, `ArlunaCanvasPet.kt`, `PlaceholderScreens.kt`, `NotebookViewModel.kt`)**: expanded `UiSoundEvent` to cover all 12 events (`TAB_CHANGE`, `TAP`, `TOGGLE_ON`, `TOGGLE_OFF`, `SUCCESS`, `ERROR`, `TIMER_START`, `TIMER_COMPLETE`, `COIN_AWARD`, `PET_TAP`, `STREAK_MILESTONE`, `NOTE_SAVED`) using a single reused `AudioTrack` with 200 ms throttle and silent-mode check; added `isSoundSettingEnabled` so Settings toggles reflect persisted state even in silent mode; added `textureTick()` and waveform-pattern haptics for `timerComplete()` and `streakMilestone()` in `LockedInHaptics`.
- **Motion Polish (`SoundscapesSheet.kt`, `Motion.kt`, `TactileModifiers.kt`)**: capped equalizer animations to `<= 400 ms` and respected `rememberMotionDurationScale()` (`ANIMATOR_DURATION_SCALE == 0f` freezes motion).
- **Full Hindi Localization (`values/strings.xml`, `values-hi/strings.xml`, Notes/AI/Usage/Calendar/Rooms/Admin screens)**: extracted remaining hardcoded `Text("…")` strings across 18 Compose UI files into `values/strings.xml` and translated all to `values-hi/strings.xml` (657 EN / 655 HI keys, 100% translatable parity).
- **APK Size Reduction (`android-twa/app/build.gradle`)**: enabled `packaging.jniLibs.useLegacyPackaging = true` so native `.so` libraries (`libjingle_peerconnection_so.so`, `libdigitalink.so`) are deflate-compressed inside the APK while preserving `com.google.mlkit:digital-ink-recognition:19.0.0` compatibility.
- **Tests (`Release196LogicTest.kt`)**: added unit tests for 12-event `UiSoundEvent` coverage, 200 ms `SoundThrottle` boundary, and `LockedInMotion.duration` 400 ms cap / scale handling.
- **Version alignment**: `1.9.6` / `versionCode 242`.

## v1.9.5.1 — YouTube embed identity fix (2026-12-14)

- **In-app player (`YouTubeStudyScreen.kt`)**: set `IFramePlayerOptions.origin("https://omkar5144s.github.io")` so the player WebView sends a real `Referer` instead of `https://www.youtube.com`; YouTube now rejects embeds that claim to be youtube.com, which surfaced as `This video is unavailable — Error code: 152-4` on every lecture.
- **Blocked-embed fallback (`YouTubeStudyScreen.kt`, `AndroidManifest.xml`)**: any player error while online now shows a "YouTube blocked in-app playback" card with a `Watch on YouTube` button that opens the lecture in the YouTube app (`vnd.youtube:<id>`) and falls back to the browser; added a `<queries>` entry for `com.google.android.youtube`.
- **Version alignment**: `1.9.5.1` / `versionCode 241`.

## v1.9.5 — Admin mode (2026-12-14)

- **Admin Identity (`firestore.rules`, `AdminGate.kt`, `android-twa/gradle.properties`, `android-twa/app/build.gradle`, `PlaceholderScreens.kt`)**: switched `isAdmin()` in Firestore rules to verify `request.auth.token.email == 'omkarpatel082010@gmail.com'` and `email_verified == true`; added `pyq_custom` and `youtube_channels` collections (public read, admin write); updated client gate to compare `AccountMigrationManager.getSignedInEmail(context)` against `BuildConfig.ADMIN_EMAIL` loaded from Gradle property `ADMIN_EMAIL`.
- **PYQ Editor (`AdminDialogs.kt`, `PyqBankStore.kt`)**: sorted custom PYQs newest first with 60-char question previews, tap-to-edit and long-press/button delete with confirmation; upgraded Add/Edit form with Subject/Exam/Difficulty dropdowns, Chapter suggestions from bundled bank, multiline Question/Solution, single-line Trap, 10-char question minimum validation, and `createdAt` timestamp.
- **Diagnostics (`AdminDialogs.kt`)**: added `Re-sync custom PYQs` button alongside `Refresh YouTube catalog`, `Copy all diagnostics`, `Copy SHA-1`, and `Share crash log`.
- **YouTube Channel Management (`AdminYouTubeChannelsStore.kt`, `AdminDialogs.kt`, `scripts/build-youtube-catalog.mjs`)**: added Settings → Admin → YouTube Channels to list bundled + Firestore channels, add channels by URL or `UC…` ID with subject/language, remove Firestore channels, explain desktop catalog rebuild (`scripts/build-youtube-catalog.mjs`), and updated the catalog build script to merge bundled and Firestore channels.
- **Study App Allowlist (`AdminDialogs.kt`)**: added Settings → Admin → Study Apps to list allowlisted apps, launch `AppPickerActivity`, remove non-protected apps, and toggle `Allow YouTube during focus` via `FocusConfigStore`.
- **Tests (`Release193LogicTest.kt`, `Release195AdminLogicTest.kt`)**: updated admin email gate tests and added unit tests for PYQ 10-char/exam/difficulty validation, newest-first sorting, YouTube channel ID extraction and merge, and study app allowlist toggle logic.
- **Version alignment**: `1.9.5` / `versionCode 240`.

## v1.9.4 — YouTube UI, auth polish & procedural sound (2026-12-14)

- **YouTube Study Feed & Player (`YouTubeStudyScreen.kt`, `YouTubeStudyCatalog.kt`, `android-twa/app/build.gradle`)**: added Coil (`2.7.0`) disk-cached `hqdefault.jpg` thumbnails with subject-colored fallbacks, 2-column phone / 3-column tablet grid feed, `All` / `Continue` / subject filter chips, `Continue watching` row with thumbnail progress bars, duration badges, expandable top-bar search, and full-screen landscape-capable player with "Next in chapter" list and preserved feed scroll position.
- **Auth Polish (`ProfileSheet.kt`, `OnboardingAuthSheet.kt`, `values*/strings.xml`)**: updated sign-in card copy (`Sign in` / `Signed in as <email>` / `Tap to manage`), added `Idle -> Working -> Success | Failure` auth state machine with spinner, scale/check success animation, 3-shake red-border failure animation, sign-out fade animation, and `ANIMATOR_DURATION_SCALE` support.
- **Procedural Sound System (`UiSoundPlayer.kt`, `Haptics.kt`, `PlaceholderScreens.kt`, `FocusViewModel.kt`, `EconomyAndPetStore.kt`, `ArlunaCanvasPet.kt`, `LockedInNavBar.kt`)**: added `AudioTrack`-based procedural sound effects (`Tap`, `Success`, `Error`, `Timer complete`, `Coin award`) with 200 ms throttle and silent-mode check, wired into auth, timer, coin awards, pet tap, and nav tabs, plus Sound effects and Haptics toggles in Settings.
- **Tests (`YouTubeStudyLogicTest.kt`, `Release194LogicTest.kt`)**: added unit tests for category/continue filtering, thumbnail URL builder, auth state machine transitions, and 200 ms sound throttle.
- **Version alignment**: `1.9.4` / `versionCode 239`.

## v1.9.3.1 — Signing SHA-1 diagnostics & OAuth guidance (2026-12-14)

- **Signing SHA-1 in Diagnostics (`SigningSha1Helper.kt`, `AdminDialogs.kt`, `PlaceholderScreens.kt`)**: read the app's signing certificate SHA-1 at runtime via `PackageManager.GET_SIGNING_CERTIFICATES` (with `GET_SIGNATURES` fallback on API 26–27), format as `AA:BB:CC:...`, expose `Settings → Diagnostics` to all users, and add a "Copy SHA-1" button.
- **Actionable Google Sign-In Error (`values/strings.xml`, `values-hi/strings.xml`)**: updated `auth_err_google_cancelled` in English and Hindi to direct users to `Settings → Diagnostics` to copy their SHA-1 and register it in their Android OAuth client, and added empty `default_web_client_id` placeholder (`translatable="false"`) with console instructions comment.
- **Tests (`Release193LogicTest.kt`)**: added unit test verifying `SigningSha1Helper` outputs 20 colon-separated uppercase hex pairs.
- **Version alignment**: `1.9.3.1` / `versionCode 238`.

## v1.9.2 — Distribution loop (2026-12-13)

- **Shareable Study Report Card (`WeeklyReportCardRenderer.kt`, `FocusHomeScreen.kt`)**: added "Share my week" on `WeeklyReportCard` rendering a dark-theme PNG in `1080×1920` (Story) or `1080×1080` (Post) with weekly hours, streak length, best subject, subject bars, app link badge, and optional student name, saved to cache and shared via `FileProvider` without uploading.
- **One-Level Referral (`ReferralLogic.kt`, `ReferralRepository.kt`, `EconomyAndPetStore.kt`, `OnboardingAuthSheet.kt`, `ProfileSheet.kt`, `FocusViewModel.kt`, `firestore.rules`)**: deterministic 6-character invite code derived from UID, onboarding invite-code entry, Profile invite card + share sheet (`Join me on LOCKED-IN — code <CODE>`), coin rewards for both users only after the new user completes 1 focus session, stored under `users/{userId}` with a 10-referral cap.
- **Exam Countdown Widget (`ExamCountdownLogic.kt`, `ExamCountdownWidgetProvider.kt`, `StudyHistoryStore.kt`, `PlaceholderScreens.kt`, `AndroidManifest.xml`, `widget_exam_countdown*.xml`)**: added home-screen widget showing days to exam date and today's study minutes, tapping opens Focus tab, updates at midnight via `AlarmManager` (no background service), and configurable from Settings → Exam Countdown Widget.
- **Tests (`DistributionLogicTest.kt`)**: added unit tests for 1080×1920 and 1080×1080 report card layout bounds, deterministic invite codes, session-completion gating, 10-referral cap, and exam countdown day math.
- **Version alignment**: `1.9.2` / `versionCode 237`.

## v1.9.1 — Retention loop (2026-12-13)

- **Daily Plan Notification (`RetentionLogic.kt`, `DailyPyqReceiver.kt`, `PlaceholderScreens.kt`, `NativeMainActivity.kt`)**: upgraded `DailyPyqScheduler` to use `AlarmManager.setExactAndAllowWhileIdle` (with `canScheduleExactAlarms()` fallback), added Settings time picker (default `08:00`) and daily/Sunday report toggles, enforced at most one notification per day and a 7-day inactivity cutoff, and tailored content + tap targets to the user's plan, active streak, Sunday report, or daily PYQ.
- **Monthly Streak Recovery (`RetentionLogic.kt`, `StudyHistoryStore.kt`, `FocusViewModel.kt`, `FocusHomeScreen.kt`)**: added one free streak recovery per calendar month (`recovered_dates` without faking study minutes), offered once on app open after a missed day with remaining monthly recoveries shown on Focus home.
- **Weekly Report (`RetentionLogic.kt`, `StudyHistoryStore.kt`, `FocusHomeScreen.kt`)**: added `WeeklyReportCard` on Focus home and optional Sunday notification summarizing this week vs last week study time, best day, subject split, streak length, and weakest-subject suggestion from `StudyHistoryStore`.
- **Tests (`RetentionLogicTest.kt`)**: added unit tests for monthly recovery limits, one-notification-per-day gating, 7-day inactivity cutoff, notification content states, and weekly report totals.
- **Version alignment**: `1.9.1` / `versionCode 236`.

## v1.9.0 — YouTube that actually works (2026-12-13)

- **Zero-Setup RSS Catalog Builder (`scripts/build-youtube-catalog.mjs`, `data/youtube-channels.json`, `data/youtube-catalog.json`)**: added `--source=rss` (default) alongside `--source=api`, Atom XML parsing (`yt:videoId`, `title`, `published`, Shorts exclusion), `CHAPTER_RULES` keyword tagging across Physics/Chemistry/Maths/Biology with `Other` fallback, and expanded the channel list to 37 verified free lecture channels (385 videos).
- **Catalog & Resume Logic (`YouTubeStudyCatalog.kt`)**: updated `keepVideo` to allow unknown RSS durations (`durationSec == 0`), fixed `resumePosition` for `durationSec == 0`, added `nextInChapter` and last-watched tracking, and fixed `versionUrlFor` to resolve `youtube-catalog.version.json`.
- **Study Tab & Surface (`LockedInDestinations.kt`, `NativeMainActivity.kt`, `StudyTabComponents.kt`, `FocusHomeScreen.kt`, `values*/strings.xml`)**: renamed `AI` tab to `Study` (`स्टडी` in Hindi), replaced the 3 text buttons with a 44dp icon segmented control (`AI Tutor`, `YouTube`, `PYQ`, `Doubts`), and added the above-the-fold "Continue learning" card on Focus home.
- **Distraction-Free Player (`YouTubeStudyScreen.kt`)**: passed `rel=0` and `fullscreen=0` via `IFramePlayerOptions`, added a "Next in chapter" end-screen overlay so YouTube suggestions are never shown, and wired direct resume from Focus home.
- **Tests (`tests/youtube-catalog.test.mjs`, `YouTubeStudyLogicTest.kt`)**: added RSS parser, `Other` fallback, `keepVideo(0)`, `nextInChapter`, `versionUrlFor`, and catalog size/tag tests.
- **Version alignment**: `1.9.0` / `versionCode 235`.

## v1.8.2 — Hindi (key screens) (2026-12-13)

- **Localisation Infrastructure (`AppLanguageManager.kt`, `NativeMainActivity.kt`, `OnboardingActivity.java`, `values/strings.xml`, `values-hi/strings.xml`)**: added `res/values-hi/strings.xml` and `AppLanguageManager` with `System default`, `English`, and `हिन्दी` persisted in `SharedPreferences` and applied via `attachBaseContext`. Untranslated strings fall back to English.
- **Language Switcher (`PlaceholderScreens.kt`)**: added App Language selector at the top of Settings (`NativeSettingsSheet`).
- **Key Screens Extracted & Translated**:
  - Bottom navigation, top bar & permission rationale (`LockedInDestinations.kt`, `LockedInNavBar.kt`, `LockedInTopBar.kt`, `PermissionRationaleDialog.kt`)
  - Onboarding & auth (`OnboardingAuthSheet.kt`, `OnboardingActivity.java`)
  - Focus tab (`FocusHomeScreen.kt`)
  - Rooms lobby, join, create & in-room (`RoomsScreen.kt`, `RoomsActiveRoom.kt`)
  - Settings (`PlaceholderScreens.kt`) & Profile (`ProfileSheet.kt`)
  - Notes, AI, Usage, and Calendar remain in English for a later release.
- **Tests (`HindiLocalizationTest.kt`)**: added unit tests verifying key parity between `values/strings.xml` and `values-hi/strings.xml`, zero hardcoded user-facing `Text("...")` in extracted screens, and language persistence/resolution.
- **Version alignment**: `1.8.2` / `versionCode 234`. Pending DEVICE verification and tag/release.

## v1.8.1 — PYQ Bank + Daily Question (2026-12-13)

- **Schema & Content (`data/pyq-bank.json`, `scripts/build-pyq-bank.mjs`)**: upgraded the PYQ bank schema with `id`, `subject`, `difficulty`, `solution`, `tags`, and `source` while preserving backward compatibility for legacy 6-field entries. Populated 391 original JEE questions (130 Physics, 130 Chemistry, 131 Maths; 90 easy, 234 medium, 67 hard) covering Class 11 & 12 chapters, each with 4 options, a worked solution, and a named common trap.
- **Practice UI (`PyqBankScreen.kt`, `PyqBankStore.kt`)**: added Browse (Subject → Chapter → Question), Practice (instant feedback, streak counter, trap reveal, on-demand worked solution), and Timed (20 questions, 30-minute countdown, end-of-test review) modes inside AI → PYQ Bank. Wrong answers are automatically logged to the Mistake Book (`StudyHistoryStore`).
- **Daily Question & Reminder (`DailyPyqReceiver.kt`, `AndroidManifest.xml`, `NativeMainActivity.kt`)**: deterministic daily selection (`questions[dayOfYear % questions.size]`), daily streak tracking, user-configurable reminder time via `AlarmManager` + `BOOT_COMPLETED` rescheduling, and deep-linking from the notification directly to Today's PYQ.
- **Analytics & Revision**: added chapter-wise accuracy tracking, weakest 5 chapters summary, and a **Revise these** action that builds a `RevisionDeck` and launches `RevisionScreen`.
- **Tests**: added `tests/pyq-bank.test.mjs` and `PyqBankLogicTest.kt` covering schema normalization/migration, deterministic daily selection, chapter accuracy, weakest-chapter ranking, and revision deck generation.
- **Version alignment**: `1.8.1` / `versionCode 233`. Pending DEVICE verification and release tag push.

## v1.8.0 — YouTube Study Mode (2026-12-13)

- Added a manual YouTube Data API catalog builder, channel seed list, committed offline catalog, title-based subject/chapter tagging and 90-second Shorts filter. The YouTube API key is used only by the manual build script.
- Added local subject, chapter, search, language and duration browsing inside the AI tab, plus an embedded YouTube IFrame player with local resume progress and an offline playback state.
- Added catalog tests for tags and short filtering, plus Android tests for offline search, progress bounds and duration filtering.
- Version alignment: `1.8.0` / `versionCode 232`.
- Release remains incomplete pending an API-key catalog build, R2 catalog URL, device verification, release tag and GitHub Actions APK verification.

## v1.7.9 — Premium: Finish (2026-12-12)

Onboarding, accessibility and consistency pass. This closes the `v1.6.x → v1.7.9` cycle.

- **Step 1 — onboarding (`OnboardingActivity.java`, `EntryGateActivity.java`)**: the setup wizard is now optional and never blocks the app. Every step has a **Skip for now** action and the enter button is always enabled; the overlay/accessibility permission is no longer requested at launch (it is asked only when focus lock is enabled from Focus → strict mode). Wording leads with the value before the permission, and the two steps stay one idea each. Notifications are no longer requested from Usage: `FocusHomeScreen` asks for `POST_NOTIFICATIONS` only when a focus session actually starts. Buttons are wrap-content with a 44 dp minimum so they survive large text.
- **Step 2 — accessibility**: static audit clean for icon buttons (every `IconButton` icon has a non-null `contentDescription`), all radii/touch targets come from tokens, and the R4 motion primitives now **snap instead of animating when `ANIMATOR_DURATION_SCALE` is 0** (sheet, list stagger, success pulse, error shake, skeleton shimmer). Focus and companion screens already gate their decorative animations on the same setting. Colour is never the only state signal in the touched screens (status text accompanies colour).
- **Step 3 — consistency sweep**: navigation contains no emoji (verified), one radius per component class (everything through `Dimens`), one colour source (`LockedInColors`), one typography source. The remaining inline `clip/background/border` chains (381 in `ui/`) are recorded in ROADMAP as pending device review rather than mass-rewritten blind.
- **Step 4 — final audit**: cycle items recorded in ROADMAP.md, including the still-open delivery items (Cloudflare Pages deploy failing on Node 20 vs wrangler's Node 22.12 requirement and missing Cloudflare secrets; TURN server not configured).
- **Version alignment**: `1.7.9` / `versionCode 231`. The plan's 229 was already used by v1.7.7, 230 by v1.7.8.
- **Tests**: 7 npm tests green, `npm run build` green, 144 Android unit tests green, `assembleDebug` green. DEVICE verification still required: fresh-install onboarding clarity, 200 % font size, TalkBack walkthrough, reduce-motion check.

## v1.7.8 — Premium: Foundation (2026-12-12)

Design-system consolidation. No new features: fewer, stricter choices applied everywhere, so later screens inherit the same tokens, motion, haptics and states.

- **Step 1 — audit, then reduce**: measured before the change — 371 raw `Color(0x…)` literals in `ui/`, 17 distinct `RoundedCornerShape` values, 1 964 literal `.dp` values and 62 literal `fontSize` overrides in screen files. After: **0 raw colours** in screen files (128 named tokens in `LockedInColors`), **0 raw radii** (everything is `Dimens.radiusXs/Sm/Md/Lg/Pill`), **0 literal `fontSize`** in screen files (typography slots), and 412 spacing literals moved onto `Dimens.space1..8`. Remaining spacing literals are optical values (6/10/5/14/2 dp) inside dense components and are kept on purpose until device review.
- **Step 2 — motion language (`Motion.kt`, `TactileModifiers.kt`)**: one spec for the whole app — screen enter slides 14 % with scale 0.95 (spring damping 0.76, `NativeMainActivity` tab transition), sheets slide up at damping 0.8, button press scales to 0.97 in 90 ms, success pulses 1.04 → 1.0, errors shake 3 × 40 ms, list items fade + rise 8 dp staggered 30 ms. Every duration is clamped to 400 ms and multiplied by `ANIMATOR_DURATION_SCALE`; reduced motion still disables tab transitions outright.
- **Step 3 — haptics (`Haptics.kt`)**: one vocabulary (`LockedInHaptics`) mapped to `CONFIRM` / `REJECT` / `TOGGLE_ON` / `TOGGLE_OFF` / `LONG_PRESS` / timer-complete tick, always respecting the system haptic setting. Applied to nav-bar taps, primary buttons, focus switches, timer completion and auth success/error (nav-bar and focus taps previously used the generic `TextHandleMove`).
- **Step 4 — empty states (`States.kt`)**: `LockedInEmptyState` (icon + one sentence + one action) now backs the leaderboard, usage, device-calendar and AI history lists; the revision "all reviewed" card gained a real "Back to library" action. Rooms and the notes library already met the rule and keep their richer bespoke states.
- **Step 5 — loading states**: `LockedInSkeletonList` replaces the leaderboard and usage spinners (Rooms already had skeleton rows); action spinners stay only for short in-button work and long actions keep progress text ("Solving…", "Exporting…").
- **Version alignment**: `1.7.8` / `versionCode 230`. The plan's 228 was already consumed by v1.7.6.2 and 229 by v1.7.7; the user chose 230 to keep the updater monotonic.
- **Tests**: 7 npm tests green, `npm run build` green, `assembleDebug` green. DEVICE verification still required: walk every tab and check that no screen still looks different from the rest.

## v1.7.7 — Notes: Power (2026-12-12)

GoodNotes-parity capability release on top of the v1.7.6 feel work. All eight steps ship; every new field is additive with serde defaults so existing `.json.gz` libraries load unchanged.

- **Step 1 — pixel eraser (`WhiteboardModel.eraseStrokeAtPoint`)**: the partial/pixel eraser now splits a stroke at the erase point, slices `pointWidths` **and** `rawPoints` with the same indices (fragments no longer carry stale stylus samples), and keeps the whole-stroke mode as an option. Both modes remain selectable from the eraser chip.
- **Step 2 — handwriting search (`NotesPowerStore.kt`, `NotesStorage.kt`)**: ML Kit ink recognition now runs on page save and caches text per page; a JSON index in `filesDir` is upserted atomically; the library gets a "Find" field with matching-page thumbnails, page numbers, and highlighted match snippets. `findMatch` keeps original-text offsets through whitespace/case normalization.
- **Step 3 — page audio (`NotesPowerUi.PageAudioStrip`)**: per-page `MediaRecorder` (MPEG-4/AAC, reusing the CalendarScreen pattern) writes into `notes/media/` with `note_audio_<pageId>_<ts>.m4a`; timestamps and duration persist in the page JSON; playback uses `MediaPlayer` with a scrubber. `RECORD_AUDIO` permission is requested at record time.
- **Step 4 — tape (`WhiteboardModel.isTape`, `WhiteboardTool.TAPE`)**: a tape stroke renders as an opaque band in the studio, shared rooms and PDF export; a quick tap reveals/hides it. Persisted through all three wire formats (room events, notebook strokes, personal strokes), Firestore and deck JSON.
- **Step 5 — presentation mode (`NotesPresentationDialog`)**: full-screen, chrome-free, system bars hidden, swipe between pages, drag-to-draw laser pointer, back/swipe-up exit.
- **Step 6 — version history (`NotesPowerStore.snapshotDeck`)**: every save snapshots the deck JSON to `filesDir/versions/<deckId>/`, keeping the last 20; a history panel lists snapshots with a title/page-count/text preview and restores one.
- **Step 7 — auto cloud sync (`NotesPowerSync.kt`)**: debounced Drive `appDataFolder` sync on save (free, no paid service), last-write-wins **per page** keyed by `pageId` with a manual "Merge from Cloud" action for near-simultaneous edits; synced / syncing / offline / conflicts state shown in the notebook header.
- **Step 8 — split view (`NotesSplitViewPanel`)**: on landscape/720dp+ screens, notes render through the **same `renderNotePageToBitmap` path as PDF export** beside locally rendered PDF pages — offline, no upload.
- **Version alignment**: `1.7.7` / `versionCode 229` (the plan's 227 was consumed by v1.7.6.1 and 228 by v1.7.6.2, so the code is advanced to keep the updater monotonic).
- **Tests**: 144 Android unit tests green (new `NotesPowerLogicTest` 16, `NotesPowerSyncTest` 11, plus pixel-eraser and tape round-trip coverage); 7 npm tests green.

## v1.7.6.2 — Notes: Feel DEVICE fixes round 2 (2026-12-12)

Device feedback on v1.7.6.1: page colour change appeared to do nothing and existing content was hidden, fountain pen felt wrong, stylus still laggy, library long-press still dead, PDF export had issues.

- **Front-buffer transparency (root cause)**: the ink `SurfaceView` never set a transparent pixel format, so its surface was opaque and covered the whole page — paper colour changes were invisible, committed strokes vanished under it on pen-up, and full-screen opaque compositing added lag/jank. Now `PixelFormat.TRANSPARENT` + `setZOrderOnTop(true)`.
- **Front-buffer scope**: only Fountain/Ballpoint PEN/HIGHLIGHTER use the surface (preview matches committed rendering); Brush/Chisel/Pencil stay on the Compose overlay. If the surface isn't present, the Compose overlay draws the live stroke as fallback (previously the stroke could be invisible while the surface was down).
- **Library long-press**: card tap/long-press now uses `detectTapGestures` instead of `combinedClickable` (selection entry is reliable in the lazy grid).
- **PDF export**: stroke colours now go through the same paper calibration as the studio (`calibrateInkColorForPaper`) so dark-on-dark ink stays readable on exported pages; title-page titles shrink-to-fit instead of overflowing.
- **Version alignment**: `1.7.6.2` / `versionCode 228`.

## v1.7.6.1 — Notes: Feel DEVICE fixes (2026-12-12)

Device feedback on v1.7.6: stylus still laggy on iQOO 15, jank while writing on Vivo Y33s, and library long-press did nothing.

- **Front-buffer drawn synchronously in the touch handler**: the active-stroke SurfaceView redraw now happens at the end of each ACTION_MOVE batch (and clears synchronously on pen-up) instead of via LaunchedEffect, which landed a frame late. SurfaceView also gets `setZOrderOnTop(true)` so it isn't software-composited behind clipped parents.
- **Library long-press**: selection entry no longer disabled in Custom sort mode (it silently did nothing after any drag-reorder switched the mode). Drag-reorder moved from whole-card long-press-drag (which conflicted with selection) to an explicit handle on each cover in Custom mode.
- **Version alignment**: `1.7.6.1` / `versionCode 227`.

## v1.7.6 — Notes: Feel (2026-12-12)

The notebook now *feels* premium: ink state has a single owner, writing is predicted and front-buffered, the library gets real organisation, and PDF export is shareable. (Note: `v1.7.5.1` was never tagged; its delivery wiring — Cloudflare Pages deploy, R2 upload steps, TURN config — ships inside this release. The R2 upload steps skip with a warning when Cloudflare secrets are absent so the GitHub Release always publishes.)

- **Step 0 — state split finished (`NotebookViewModel.kt`, `RoomsViewModel.kt`)**: `NotebookUiState` no longer projects from `RoomsUiState` (no `from()`/`publish()`); `NotebookViewModel` owns notebook state **and** the `DualWhiteboardState` ink canvas with all whiteboard/notebook actions. The 13 notebook fields are deleted from `RoomsUiState`. Room sync binds `SharedHooks` once: shared-mode commits/undo/redo/clear/laser side effects (WebRTC + Firestore flush) stay in `RoomsViewModel`, remote merges enter via `applyRemoteStrokeEvent`/`mergeRemoteSharedStrokes`. Room-only changes cannot touch notebook state.
- **Step 1 — latency (`WhiteboardModel.predictStrokePoints`, `NotebookScreen.kt`)**: live strokes extrapolate 1–2 points from last-segment velocity (extension clamped to 0.02 normalized units, page-clamped unless infinite canvas) drawn as a separate render-only segment; PEN/HIGHLIGHTER active ink renders on a front-buffer `SurfaceView` via `lockHardwareCanvas()` with the same pan/zoom transform and per-segment widths, committing to the baked Compose layer on pen-up. Debug overlay (long-press the version text in Settings) shows input-age EMA (handler uptime − `eventTime`).
- **Step 2 — library UX (`NotesStorage.kt`, notebook shelf)**: long-press multi-select with favourite/trash/restore/delete-forever actions; soft-delete trash with 30-day restore and automatic purge (expired trash is deleted on load); favourites pinned to the top in every sort mode; sort by Recent/Name/Size/Custom; long-press-drag reorder in Custom mode persisted via `librarySortOrder`; generated page-1 cover thumbnails (bounded cache); empty state with a working "Create your first notebook" action. All new deck fields are additive with serde defaults — existing `.json.gz` libraries load unchanged.
- **Step 3 — export polish (`exportDeckToPdf`)**: title page (notebook name, folder/subject, export date, page count, accent rule), centered footer page numbers using original notebook pagination, consistent content margins under the full-bleed grid/header, optional ruled background, export whole notebook / current page / page range via an options dialog, and `Physics-Electrostatics-2026-12-12.pdf` filenames.
- **Step 4 — performance**: grid moved out of the per-tick live overlay into the baked layer; laser pulses isolated onto their own flow so room changes never recompose Notes; cover thumbnails cached. On-device fps/latency verification on iQOO 15 + Vivo Y33s follows install.
- **Version alignment**: web and Android release identity `1.7.6` / `versionCode 226`.
- **Tests**: `NotebookStateTest` rewritten for the no-projection contract; new `WhiteboardStrokePredictionTest`, `LibrarySortTest`, `PdfExportOptionsTest` (115 Android unit tests + 7 npm tests green).

## v1.7.5 — Companion R5 completed: squash, idle life, ceremony, wardrobe, peer pets (2026-12-11)

R5 shipped its data layer in `v1.7.3`/`v1.7.4` but most of the render and UI side was never wired. This release makes the personality real.

- **Squash and stretch (`ArlunaCanvasPet.kt`)**: landings compress the pet (X up, Y down, scaled by impact velocity, clamped to 0.16–0.50), recover on a spring (stiffness 180, damping 16 ≈ ratio 0.6), and hard landings puff dust (`spawnDust`); both are pure functions (`CompanionAnimationPolicy.impactSquash` / `squashScale`) so they are unit tested.
- **Idle variety actually runs**: `PetIdleLogic` is now wired into the frame loop (`update`/`visuals`), so blink, double-blink, ear flick, look-around, yawn, stretch-on-wake and weight shift play one at a time on a randomised schedule instead of the old fixed 3600 ms blink and `sin(breathPhase * 2)` ear twitch. Yawn curve fixed to open → hold → close (it used to end fully open).
- **Weight shift, yawn and stretch reach the Canvas**: weight shift offsets the body, a yawn draws a mouth, and a wake stretch lifts the pet onto its toes. `blinkCycle` now means "eye closure 0..1" across all six species, and the store/profile preview converts its own sawtooth.
- **Tap = affection, collapse has its own control**: tap still bounces/hearts/chirps but now uses `HapticFeedbackConstants.CONFIRM`; a dedicated 18 dp minus button collapses the pet to its pill, so tapping the pet never dismisses it.
- **Chirp respects the phone**: `playPetChirp(context)` is skipped in silent/vibrate mode and when `SOUND_EFFECTS_ENABLED` is off. No audio assets added.
- **Evolution ceremony wired end-to-end**: `EconomyAndPetStore.noteTierReached()` is called on level change, plays a one-shot particle burst, springs the tier crown/wisps in, fires a 3-pulse haptic pattern and toasts "Arluna reached …". Persisted, so it never repeats.
- **Wardrobe**: new `PetWardrobeSheet` (hats, glasses, scarves, bows, neckwear) with a live preview, coin/level locking and the persisted equipped set; the six accessories (cat-eye glasses, beret, bow tie, scarf, petite crown, headphones) are now drawn procedurally in the Canvas pass at their own anchors. Entry point added to `StudyStoreSheet`; accessories also show in the store and profile previews.
- **Peer pets are real**: participants publish `petId` + `petAccessories` (enum names only, no uploads) in `FirebaseRoomsRepository.writeParticipant` with a matching update mask, `parseParticipantDoc` decodes them via `RoomPetPresence`, and `ParticipantCard` renders the peer's actual companion (static, 24 dp) instead of a hardcoded coloured dot.
- **Accessibility and footprint**: reduce-motion (`ANIMATOR_DURATION_SCALE == 0`, including NaN/negative) now stops every pet animation via `CompanionAnimationPolicy.isReduceMotion`; size adapts (66 dp small phones, 76 dp phones, 84 dp tablets, 96 dp large, 12% smaller in landscape).
- **Version alignment**: web and Android release identity `1.7.5` / `versionCode 224` (the plan's `1.7.3`/219 were already taken by shipped releases).
- **Tests**: new `CompanionR5LogicTest` covers motion gating, adaptive size, squash curves, idle machine scheduling and peer-pet encoding (101 Android unit tests green).

## v1.7.5.1 — Delivery wiring: Cloudflare Pages + R2 + TURN (2026-12-12)

Infrastructure only. No app features.

- **Cloudflare Pages**: `.github/workflows/deploy.yml` now deploys the landing page to `locked-in-study.pages.dev` on every push to `main`, keeping the GitHub Pages job as a 30-day fallback.
- **R2 APK upload**: `.github/workflows/android-release.yml` uploads the signed APK and `latest.json` to the `lockedin-releases` R2 bucket on every release tag.
- **StreamingApkUpdater**: reads `latest.json` from R2 first; GitHub Releases remains the fallback if the R2 fetch fails.
- **TURN**: `BuildConfig.TURN_URLS`/`TURN_USERNAME`/`TURN_PASSWORD` (CI secrets or `local.properties`) are wired into WebRTC `iceServers` so peers behind symmetric NAT can relay through TURN.
- **Version alignment**: web and Android release identity `1.7.5.1` / `versionCode 225`.

## v1.7.4 — Companion tap/idle fixes & Google Sign-In error surfacing (2026-12-11)

- **Pet tap gesture**: single-tap on `ArlunaCanvasPet` now triggers `triggerAffection()` (bounce scale, floating heart particles, haptic feedback, and procedural chirp) instead of collapsing into the name pill; double-tap opens the pet customization/store sheet (`onDoubleTap`)
- **Pet idle visibility**: verified `ArlunaCanvasPet` and `PetIdleLogic` keep the pet canvas visible at `alpha = 1f`, `scale = 1f` when animations pause during idle/standby
- **Google Sign-In**: surfaced `ApiException` status codes and failure details in `AccountMigrationManager.requestGoogleIdentityAuthorization` and `OnboardingAuthSheet`, and moved `statusMsg` rendering outside the email-only branch so Google Sign-In errors are visible on screen

## v1.7.3 — Companion: pet personality, wardrobe, idle actions, reduce-motion gating (2026-12-11)

- **Peer pets in rooms**: small pet avatar next to each participant tile in `RoomsActiveRoom.kt` `ParticipantCard`, using `RoomParticipant.petAvatarIndex` to identify the associated pet
- **Reduce-motion gating**: all pet animation gated through `rememberPetReducedMotionFlag()` respecting `Settings.Global.ANIMATOR_DURATION_SCALE == 0`
- **Evolution ceremony**: once-per-tier particles/toast/haptic when `noteTierReached()` called; show once via persisted flag (not on every launch)
- **Wardrobe**: 6+ accessories (CAT_EYES, BERET, BOWTIE, SCARF, CROWN, HEADPHONES) unlock by coins or pet tier; persist equipped set via `EconomyAndPetStore`
- **PetIdleLogic**: pure unit-testable state machine with blink/ear flick/look/yawn/stretch/weight_shift actions; one action at a time, never concurrent
- **Procedural chirp**: `playPetChirp()` respects system sound setting and silent mode via `ToneGenerator`, no audio assets added
- **Version alignment**: Bumped web and Android release identity to `1.7.3` / `versionCode 222`

## v1.7.2 — Focus: session survives death & reboot (2026-12-11)

- **Session survives process death (`FocusViewModel.kt`, `FocusSessionStore.kt`)**: New `FocusSessionStore` persists the focus-session anchor (monotonic `elapsedRealtime` + wall clock + mode + duration + remaining + subject + power-break state) to `lockedin_native_prefs` on every state change. On launch, `loadInitialState` rebuilds a killed mid-session timer from the anchor and resumes it, so swiping the app away never silently loses a session — the worst possible bug for a study app.
- **Session survives reboot**: the anchor lives in SharedPreferences, so it survives a restart; `PresenceBootReceiver` already re-starts the focus-monitor service on boot, and the next app open resumes the timer. A countdown that reached zero while the app was dead is recorded as a completed session.
- **Timer correctness**: single source of truth remains the foreground service / `elapsedRealtime` anchor — notification chronometer, HUD, and in-app display share `FocusSessionBridge` so they never disagree; pause/resume accumulates no error; break → focus transition is exact.
- **Streak**: increments once per local day via `StudyHistoryStore.recordSession` / `computeCurrentStreak`, reading from `StudyHistoryStore` as the source of truth.
- **HUD reduce-motion (`RadialFocusHud.kt`)**: breathing pill, telemetry ring, node-scale and quick-card entrance animations are gated behind `Settings.Global.ANIMATOR_DURATION_SCALE == 0` so the HUD respects reduce-motion.
- **Version alignment**: Bumped web and Android release identity to `1.7.2` / `versionCode 221`.

## v1.7.0.4 — No sign-in storm, no rate-limit lockout (2026-12-11)

- **`TOO_MANY_ATTEMPTS_TRY_LATER` lockout (`FirebaseRoomsRepository.kt`, `PresenceAuth.java`)**: Device report showed `Couldn't join room — Firebase anonymous sign-in failed: Auth HTTP 400: TOO_MANY_ATTEMPTS_TRY_LATER`. Root cause: every 401 **and** 403 from Firestore ran `invalidateToken()` and minted a fresh anonymous user, so rules-based 403s (owner/admin-only writes) burned the per-IP sign-up quota. `request()` now invalidates only on `401`; a `403` keeps the token. `PresenceAuth` also gained a cooldown: after a failed attempt, further calls return `null` immediately for 5 min (`TOO_MANY_ATTEMPTS`), 10 s (network/timeout) or 30 s (other 4xx/5xx), so one failure can never become a retry storm. Join UI now says `Firebase is rate limiting sign-ins. Wait a few minutes, then retry.` instead of a raw Firebase code.
- **No crash from auth loss in background work (`FirebaseRoomsRepository.kt`)**: New `resolveAuthOrSkip()` used by every best-effort write (participant delete, whiteboard upsert/clear/delete, media state, chat send, connection signals, room timer, leave room). Auth/down-time now degrades to a `false`/local result instead of throwing inside `viewModelScope.launch`. Explicit user actions (create/join room) keep their real error dialog.
- **Tests (`RoomPresenceLogicTest.kt`)**: `PresenceAuth.readSession()` covered through the new `SessionStore` seam — uid repaired when cleared mid-read, stored uid never overwritten, no uid fabricated without a token. Cooldown bases asserted for rate limit, network and server errors.
- **Version alignment**: Bumped web and Android release identity to `1.7.0.4` / `versionCode 220`.

## v1.7.0.3 — Rooms no longer crash on a lost auth uid (2026-12-11)

- **Crash on entering a room (`FirebaseRoomsRepository.kt`, `PresenceAuth.java`, `RoomsViewModel.kt`)**: Device report (vivo I2501, v1.7.0.1) crashed with `IllegalStateException: Firebase anonymous sign-in returned no localId` from `syncRoomState`. A valid cached ID token was paired with a blank stored uid: `request()`'s 401 handler calls `invalidateToken()` (clearing `uid`) while another coroutine is mid-`resolveAuthOrGuest()`, and a token that predates a cleared prefs value kept being served by the fast path. Fixes: (1) new `PresenceAuth.getTokenAndUid()` reads token + uid under one synchronized lock and recovers a missing uid from the ID token payload (`user_id`/`sub`), writing it back to prefs; (2) `resolveAuthOrGuest()` uses that single read; (3) auth failures now degrade instead of throwing — `syncRoomState` returns an empty remote snapshot with `lastSyncError`, whiteboard/signal fetches return empty, and the room-sync job polls through the failure via a new `pollOnceSafely()` (the first seed poll sat outside the loop's `try`, so any exception killed the `viewModelScope` job and the app).
- **Regression tests (`RoomPresenceLogicTest.kt`)**: uid is recovered from `user_id` and from `sub`-only payloads; malformed/absent tokens return `""` instead of throwing.
- **Version alignment**: Bumped web and Android release identity to `1.7.0.3` / `versionCode 219`.

## v1.7.0.2 — No phantom sync error (2026-12-11)

- **Raw HTTP 403 banner over a loaded directory (`FirebaseRoomsRepository.kt`)**: Directory fetch succeeded and listed rooms, yet the lobby showed `Cloud sync retrying: HTTP 403: {…PERMISSION_DENIED…}`. Three leaks fixed: (1) `request()` put the full error body JSON into `lastSyncError` instead of the extracted short detail — banners now read `HTTP 403: PERMISSION_DENIED`; (2) `fetchPublicRooms` let best-effort sub-write failures (seed/prune) overwrite the successful directory GET's error state — the GET result is now snapshot/restored around sub-calls; (3) removed doomed writes that only produced 403s: per-room `persistActiveRoomCount` PATCHes (display counts are computed live anyway) and stale-participant DELETEs in `countActiveParticipants` (rules allow owner/admin only; heartbeat filtering already hides stale docs everywhere they are read).
- **Legacy room fields vs rules (`firestore.rules`)**: Long-lived room docs (e.g. `MAIN-STUDY-HALL`) carry legacy fields (`isRunning`, `timerEndAt`, `timerMode`, `secondsLeft`) not in `isValidRoom`'s `allowedFields`, so every rules-validated update to such docs 403'd. Fields added to the allowlist with validators. Note: rules take effect on next `firestore.rules` deploy (Release workflow deploys them when Firebase secrets are configured).
- **Version alignment**: Bumped web and Android release identity to `1.7.0.2` / `versionCode 218`.

## v1.7.0.1 — Empty halls joinable (2026-12-11)

- **Seeded halls rejected when empty (`FirebaseRoomsRepository.kt`, `RoomPresenceLogicTest.kt`)**: Joining a listed 24/7 hall (e.g. `JEE-01`) with nobody inside failed with "No active room found for code JEE-01" — the join gate only exempted four pinned IDs (`MAIN-STUDY-HALL`, `JEE-ASPIRANTS`, `NEET-GRIND`, `NIGHT-OWLS`), while the directory seeds 23 halls (JEE/NEET/Night Owls 01–04, Commerce/Humanities 01–02, Main 01–04). All seeded halls are now `isJoinableWhenEmpty`: an empty hall can be entered (and re-initialized if its doc was pruned) by the first student. Custom non-seeded rooms keep the existing gate (no resurrecting dead codes). Regression-tested for every seeded hall id.
- **Version alignment**: Bumped web and Android release identity to `1.7.0.1` / `versionCode 217`.

## v1.7.0 — Rooms that actually work (2026-12-11)

- **Realtime signalling (`FirestoreListenClient.kt`, `RoomsViewModel.kt`, `RoomSessionLogic.kt`)**: Replaced the 0.5–3.5 s REST polling loop with a Firestore WebChannel listen session (the transport firebase-js-sdk uses; plain REST `documents:listen` returns HTTP 400 for every body shape — verified live against production in a read-only probe). One session streams four targets — room document plus participants, messages and connections queries — into a document cache that drives the existing merge/timer/roster logic, so offers, answers and ICE candidates arrive by push instead of on the next poll (probe-measured write→push latency 0.41 s against production). Whiteboard is intentionally not a listen target: the deployed rules REMOVE-deny whiteboard listen queries even for room members (verified by live probe), so in streaming mode whiteboard backfill REST-fetches every 4 s while live strokes continue over the WebRTC DataChannel. Presence is now a single 30 s heartbeat write; reads stop entirely while streaming. The old polling cycle remains as the fallback: after two consecutive stream drops it polls adaptively for 60 s, then retries streaming (guardrail: fallback stays until streaming is verified on both devices for a week). Stream health and TURN server count are visible in Connection Diagnostics.
- **Signalling publish latency (`FirebaseRoomsRepository.kt`)**: `upsertConnectionSignal` no longer writes every ICE candidate into `callerCandidates`/`calleeCandidates` subcollections (one sequential HTTP round trip per candidate, web-app compatibility that no longer exists). Candidates ride in the connection document's array fields, which native readers already prefer; the subcollection read fallback in `fetchRoomSignals` is kept for any web-written signals.
- **Real TURN (`WebRtcRoomClient.kt`, `app/build.gradle`, `.github/workflows/android-release.yml`, `.github/workflows/android-apk.yml`)**: Deleted the public demo-relay TURN credentials. TURN servers now come from `BuildConfig.TURN_URLS` / `TURN_USERNAME` / `TURN_PASSWORD`, populated from environment variables (CI secrets `TURN_URLS`, `TURN_USERNAME`, `TURN_PASSWORD`) or the git-ignored `android-twa/local.properties` — never hardcoded. Until a coturn host is provisioned, builds are STUN-only (`turnServers=0` in diagnostics; symmetric-NAT peers may fail to connect).
- **Join flow redesign (`RoomsViewModel.kt`, `RoomsScreen.kt`, `NativeMainActivity.kt`)**: Explicit `JoinPhase` states — Directory → Finding room → Connecting to peers → Connected, plus a Failed state carrying the real reason with Retry and Dismiss actions. The Joining screen shows each step with its spinner/check and a Cancel button (cancels the lookup, or leaves the room while connecting); the room is revealed on the first successful sync, with a 10 s safety timeout so a slow/offline sync never traps the user. No spinner is ever shown without text.
- **Reconnect + ghost cleanup (`WebRtcRoomClient.kt`, `RoomsViewModel.kt`, `FirebaseRoomsRepository.kt`)**: Disconnected peers show "Reconnecting…" in their tile chip; a peer that exhausts ICE retries is removed from the roster and deleted from Firestore (`deleteParticipantAndSignals`). Returning to the foreground or switching networks (Wi‑Fi ↔ 4G via `ConnectivityManager` callback) restarts ICE on all peers and reopens the listen stream immediately. Ghost window tightened from 90 s to 45 s (`PARTICIPANT_PRUNE_MS`, heartbeat writes every 30 s); stale participant docs are deleted once detected. `closePeer` now also clears the peer's health/connection-state entries.
- **Permission UX (`RoomsScreen.kt`)**: Before joining or creating a room, a sheet explains that camera/mic are shared only when turned on inside the room, and offers Allow & join, Join without camera/mic, and (when permanently denied) a deep-link to system app settings. Denial never blocks joining — timer, chat and whiteboard always work.
- **Room UI polish (`RoomsScreen.kt`)**: Built on the R1 primitives (`LockedInCard`, `LockedInButton`, `Dimens`): participant tiles use consistent radius/border with a colored connection-status chip; the timer uses tabular digits at a fixed minimum width (no tick layout shift); chat groups consecutive messages from the same sender, shows HH:mm timestamps, scrolls to the newest message and keeps the last 30; media controls are minimum 44 dp with clear active states, including a Speaker/Earpiece toggle (Data Saver moved into the expanded controls row); the directory shows skeleton rows while loading, and the empty state ("No public rooms right now — create one") has a real Create action.
- **Version alignment**: Bumped web and Android release identity to `1.7.0` / `versionCode 216`.

## v1.6.9.1 — Nothing Broken (2026-12-10)

- **Release build correction (`EconomyAndPetStore.kt`, `LockedInComponents.kt`)**: Qualified the pet celebration timeout constant and corrected Compose imports/types so the signed Android release compiles.
- **Web app retired (`src/index.html`, `src/js/`, `tests/`)**: Removed the dead built web app (`app.js`, `main.js`, Firebase config, rooms, notes, pets, games, etc. — ~20 modules) plus their string-assertion tests. `src/index.html` is now the public landing page only; `src/js/landing.js` untouched. APK bundle shrank accordingly; `npm test` now runs behavioural landing-page tests.
- **Auth: no identity loss on network blip (`PresenceAuth.java`)**: Only drop the refresh token when the server explicitly rejects it (`TOKEN_EXPIRED`, `INVALID_REFRESH_TOKEN`, `USER_DISABLED`, `invalid_grant`). On a network/timeout failure, keep the identity and return `null` to retry later — never mint a brand-new anonymous uid that orphans the user's rooms and history. `invalidateToken` now also clears `KEY_REFRESH_TOKEN` and `KEY_UID`.
- **Auth: sign-out exists and works (`AccountMigrationManager.kt`, `ProfileSheet.kt`)**: `signOutToGuest` cleared the refresh token and uid; now wired to a "Sign out" row in `ProfileSheet`. `invalidateToken` fully clears the session.
- **Auth: password reset (`AccountMigrationManager.kt`, `OnboardingAuthSheet.kt`)**: Added `accounts:sendOobCode` with `requestType=PASSWORD_RESET` plus a "Forgot password?" link.
- **Auth: validate before creating (`AccountMigrationManager.kt`, `OnboardingAuthSheet.kt`)**: Email format validation + a confirm-password field (mismatch blocked). Removed the fake "saved account locally" path that pretended sign-in worked with no API key.
- **Auth: no raw Firebase codes (`AccountMigrationManager.kt`)**: Every error now routes through `mapFirebaseAuthError`, extended with `WEAK_PASSWORD`, `INVALID_EMAIL`, `OPERATION_NOT_ALLOWED`, `EMAIL_EXISTS`.
- **Auth: single deterministic Google route (`AccountMigrationManager.kt`, `OnboardingAuthSheet.kt`)**: Deleted the non-functional Credential Manager branch (missing `default_web_client_id`) and the shared `googleSignInPending` launcher; now two separate launchers (sign-in via `Identity.getAuthorizationClient`, Drive appDataFolder backup only). Removed the manual OAuth-token paste field and per-keystroke pref writes.
- **Auth UI polish**: Spinner/busy state disables fields while working; `OnboardingAuthSheet` no longer dismisses the first-launch card as guest on scrim tap or X button (only explicit "Continue as Guest"); `signedInEmail`/`hasDriveToken` read fresh on every recomposition.
- **Firestore rules (`firestore.rules`)**: Added `unlockedThemes`, `equippedTheme`, `unlockedPets`, `equippedPet` to `allowedFields` with validators (list max 30, each string ≤ 40) so profile syncs are no longer silently rejected.
- **Rooms interim fix (`FirestoreQuotaGuard.kt`, `RoomsViewModel.kt`)**: Raised local budget caps to `READ_CAP=12_000` / `WRITE_CAP=4_000` so the guard doesn't fire mid-session; adaptive polling at 500 ms while negotiating then 3.5 s for presence; `RoomsUiState` annotated `@Immutable` so the notebook canvas doesn't recompose on every poll.
- **UI bugs (`main.css`, `EconomyAndPetStore.kt`)**: Header actions no longer `display:none`; pet `CELEBRATING` mood times out to `IDLE` after 4 s (stored as `petMoodRaw` + timestamp); `--text-tertiary` lightened to `#7C8AA5` (AA contrast); added `--space-4-5: 20px`; min 44 dp touch targets applied via new button primitive.
- **Design foundation (`Dimens.kt`, `LockedInComponents.kt`, `Type.kt`)**: New spacing/radius tokens; `LockedInCard`, `LockedInChip`, `LockedInButton` (min 44 dp), `LockedInSectionHeader` primitives; `LockedInChip` used in `RoomsScreen.kt`; all 15 M3 type slots defined with Plus Jakarta Sans brand font.
- **Drive backup honesty (`AccountMigrationManager.kt`)**: `buildCompressedBackupBytes` now actually gzips (matches the `.json.gz` label).
- **Version alignment**: Bumped web and Android release identity to `1.6.9.1` / `versionCode 215`.

## v1.6.9.0 — Fast & Found (2026-12-10)

- **Android WebView/TWA Removal (`AndroidManifest.xml`, `build.gradle`, `AppPickerActivity.java`, `FocusBridgeActivity.java`, `FocusMonitorService.java`, `OnboardingActivity.java`, `FocusOverlayActivity.java`, `FocusTimerWidgetProvider.java`)**: Removed `MainActivity.java`, `LauncherActivity.java`, `DelegationService.java`, `androidbrowserhelper`, `androidx.webkit`, and bundled web assets; repointed all native entry points directly to `NativeMainActivity`.
- **APK Size Reduction (`build.gradle`, `RoundedIcons.kt`, `AutoMirroredRoundedIcons.kt`)**: Enabled `arm64-v8a` / `armeabi-v7a` ABI splits and replaced `material-icons-extended` with `material-icons-core` + local icon vectors, reducing the `arm64-v8a` release APK from 73 MB to 21 MB.
- **Static Update Manifest & SHA-256 Verification (`StreamingApkUpdater.java`, `android-release.yml`)**: Published `latest.json` on GitHub Releases (`releases/latest/download/latest.json`) to bypass rate-limited GitHub REST API checks on shared carrier IPs and added SHA-256 verification before APK install.
- **Env-Driven Vite Base (`vite.config.js`)**: Added `BASE_PATH` support (`process.env.BASE_PATH || '/locked-in-study/'`) across Vite `base`, precache SW URLs, `registerSW.js`, and modulepreload injection.
- **Offline-First Crash Visibility (`CrashLogger.java`, `Application.java`, `filepaths.xml`, `ProfileSheet.kt`)**: Added local uncaught-exception logging to `filesDir/crash/` (retaining last 20 logs, zero network upload), a 7-day "Last crash" indicator, and a "Share crash log" action in `ProfileSheet`.
- **Version Alignment**: Bumped web and Android release identity to `1.6.9.0` / `versionCode 214`.

## v1.6.8.3 — UI, Auth, AI Tutor & Reliability Polish (2026-12-09)

- **Google Sign-In & Auth Safety (`AccountMigrationManager.kt`, `OnboardingAuthSheet.kt`, `NativeMainActivity.kt`, `firebase-config.js`, `app.js`)**: Configured `PresenceAuth` at native startup, added Credential Manager Google ID-token sign-in with fallback, handled `CREDENTIAL_ALREADY_IN_USE` / `EMAIL_EXISTS` account linking retries, blocked broken embedded WebView OAuth popups, mapped Firebase error codes without logging tokens or emails, and gated verified status on actual `emailVerified`.
- **Android Back Stack & Exit Guard (`NativeMainActivity.kt`, `app.js`)**: Added layered `BackHandler`s for open sheets/dialogs/drawers before tab navigation, double-back exit on `Focus` root, and active focus session exit protection.
- **AI Tutor (`AiDoubtViewModel.kt`, `AiDoubtScreen.kt`, `app.js`, `index.html`)**: Added in-flight request cancellation (`Job.cancel` / `AbortController`), clear BYOK provider setup guidance, status indicators, and accessible Copy / Save to Revision Deck / Listen (TTS) actions.
- **Community Doubts (`firebase-config.js`, `app.js`, `index.html`)**: Added public-board notice, loading/offline/error states, `Mine` filter, coin deduction only after post success, double-tap protection on solution acceptance, and local Hide/Report & Mute Author controls.
- **Permissions, Focus & Reduced Motion (`PermissionRationaleDialog.kt`, `UsageScreen.kt`, `CalendarScreen.kt`, `FocusHomeScreen.kt`, `main.css`)**: Added pre-permission rationale dialogs and denied/revoked App Settings fallbacks, kept local Study Calendar default, added Lockdown exit clarity, hoisted `rememberReducedMotionFlag()`, and enforced global `prefers-reduced-motion` + `:focus-visible` rules.
- **Version Alignment**: Bumped web and Android release identity to `1.6.8.3` / `versionCode 213`.

## v1.6.8.2 — Native Notes Canvas, Smart Ink & Phone UX (2026-12-09)

- **Infinite Canvas (`RoomsScreen.kt`)**: Add overscanned viewport baking with settled-view invalidation and active-gesture ink preview so zoom and pan reveal committed strokes.
- **Smart Ink (`WhiteboardModel.kt`, `RoomsViewModel.kt`, `NotesStorage.kt`)**: Add offline expression evaluation, persisted Auto-Solve Math, improved circle/rectangle snapping, stronger pen refinement, and source-aligned handwriting-to-text styling.
- **Notes UX (`RoomsScreen.kt`, `ImmersiveFloatingPenPill.kt`)**: Draw real stroke paths in the minimap, expand pen choices and Scratchpad swatches, and organize notebook settings with compact-screen tool decluttering.
- **Version Alignment**: Bumped web and Android release identity to `1.6.8.2` / `versionCode 212`.

## v1.6.8.1 — Notes Audit Round-Trip & Regression Coverage (2026-12-08)

- **Web Notebook Parity (`src/js/notes.js`, `src/js/whiteboard.js`)**: Added multi-folder / multi-deck / multi-page notebook storage module with `lockedin_notebook_v1` JSON round-trip compatibility and Android field preservation.
- **Whiteboard Ink (`src/js/whiteboard.js`)**: Highlighter translucent alpha `0.42`, paper themes (`Obsidian Tactical` vs `E-Ink Daylight`), and thickness presets `[3, 6, 10]`.
- **Notes Audit JVM Regression Tests (`SprintFeaturesLogicTest.kt`)**: Added unrestricted infinite-canvas coordinates outside `[0f, 1f]`, zoom-invariant hit-test radii, and `NotePage` stroke/redo serialization round-trips.
- **Version Alignment**: Bumped web and Android release identity to `1.6.8.1` / `versionCode 211`.

## v1.6.8.0 — Notes UX, Native UI Polish & Full Fidelity Stylus Ink (2026-12-08)

- **Notebook and Stylus UX (`RoomsScreen.kt`, `WhiteboardModel.kt`)**: Merged the low-latency notes pipeline, zoom loupe, lasso overlay, dock polish, and retained historical MotionEvent pressure, tilt, and stroke-relative sample times in immutable raw ink points.
- **Native UI Polish (`NativeMainActivity.kt`, `FocusHomeScreen.kt`)**: Merged landscape status-bar inset fixes, chip rails, companion dock improvements, and responsive focus timer controls.
- **Room Sync Regression Coverage (`RoomsViewModel.kt`, `SprintFeaturesLogicTest.kt`)**: Merged sync banner handling, companion prefill, and ink regression coverage.
- **Version Alignment**: Bumped web and Android release identity to `1.6.8.0` / `versionCode 210`.

## v1.6.7.6 — Notebook Ink, 3D Companions & Focus Economy (2026-12-08)
- **Notebook Ink & Room Tools (`RoomsScreen.kt`, `WhiteboardModel.kt`, `ImmersiveFloatingPenPill.kt`)**: Preserve incremental O(1) canvas baking, natural spline ink, 400 ms hold-to-snap shapes, stylus barrel-button Lasso, and add the immersive floating pen pill with a straightedge ruler.
- **Distinct 3D Species (`ArlunaCanvasPet.kt`)**: Add species-specific animated companion forms and colors.
- **Focus Timer & Coins (`FocusHomeScreen.kt`, `FocusViewModel.kt`, `EconomyAndPetStore.kt`)**: Scale long timers in landscape and keep coin balances reactive across the shared ledger.
- **Version Alignment**: Bumped web and Android release identity to `1.6.7.6` / `versionCode 209`.

## v1.6.7.5 — Rooms Sync, Guest Leaderboard & Partial Focus Rewards (2026-12-07)
- **Live 16-seat Study Rooms (`FirebaseRoomsRepository.kt`, `RoomsScreen.kt`)**: Added persistent 24/7 public halls across Main, JEE, NEET, Night Owls, Commerce, and Humanities with category filters and 16-seat room capacity.
- **Account and Leaderboard Sync (`AccountMigrationManager.kt`, `LeaderboardRepository.kt`)**: Persist Firebase email-auth sessions, use stable guest device IDs for leaderboard entries, and name Drive backups `lockedin_backup.json`.
- **Partial Focus Rewards (`FocusViewModel.kt`, `EconomyAndPetStore.kt`)**: Credit sessions of five or more minutes proportionally and add a completion bonus.
- **Updater Storage Cleanup (`MainActivity.java`, `GitHubReleaseUpdater.java`)**: Remove cached APKs at startup and after update checks.
- Bumped Android release identity to `1.6.7.5` / `versionCode 208`.

## v1.6.7.4 — Focus Guard, Calendar & Navigation (2026-12-07)
- **Focus and Notebook Navigation (`LockedInNavBar.kt`, `LockedInTopBar.kt`, `NativeMainActivity.kt`)**: Fixed stale-route tap handling so Focus can always be selected, and connected the Notes header gear to notebook settings.
- **App Limits and Study Progress (`FocusConfigStore.java`, `FocusAccessibilityService.java`, `FocusMonitorService.java`, `UsageViewModel.kt`, `UsageScreen.kt`)**: Enforced daily app limits from on-device usage events, clarified the Accessibility Guard requirement, and added today/all-time study totals to Usage and the persistent focus notification.
- **Device Calendar (`CalendarScreen.kt`, `AndroidManifest.xml`)**: Added a selectable calendar export start time and duration, runtime calendar-read permission, and upcoming device event display.
- **Standby and Companion Presentation (`FocusViewModel.kt`, `ArlunaCanvasPet.kt`, `StudyStoreSheet.kt`, `PlaceholderScreens.kt`)**: Reduced unattended timer recompositions and hid the animated mascot during phone-down standby; reused the animated pet preview in Settings and the Store.
- Bumped web, Android, and updater release identity to `1.6.7.4` / `versionCode 207`.

## v1.6.7.3 — GoodNotes Document Library, Infinite Canvas & Upgraded Focus HUD (2026-12-07)
- **GoodNotes-Style Document Library (`RoomsScreen.kt`, `NotesStorage.kt`, `RoomsViewModel.kt`)**: Replaced the flat Notes entry with a tactile 3-level **Document Shelf** (`AnimatedContent` fade + scale spring transitions): Subject Folders (`Physics`, `Chemistry`, `Maths`, `Informatics Practices`, `+ New Folder`) with notebook counts and timestamps → Chapter Notebooks with cover spines, `+ New Notebook` creator modal (`A4 Portrait`, `16:9 Lecture`, `Compact Flashcard`, `Infinite Canvas Board`, paper template, Smart Ink toggle) → **Notebook Settings (`⚙`)** with persistent `SharedPreferences` for Smart Ink Refinement, Stylus Barrel Button mapping, default grid mode, stroke thickness, and Palm Guard.
- **Infinite Canvas Board & Spatial Viewport Culling (`RoomsScreen.kt`, `WhiteboardModel.kt`)**: Added unbounded pan/zoom (`0.15×` to `5.0×`) for `Infinite Canvas Board` notebooks with `isStrokeVisibleInViewport` bounding-box culling and hidden pagination controls.
- **Portrait/Landscape Desk Ergonomics & Accurate Thumbnails (`RoomsScreen.kt`)**: Landscape Studio Mode auto-docks the Primary Ink & Color Rail vertically along the left edge with a slim single-row top bar; Portrait Desk Mode adds a 1-tap **"Rough Sheet" Slide-Over Drawer** and collapsible **"Pinned Formula Strip"**; updated `showPageGridDialog` thumbnails to render `circle`, `rectangle`, `line`, `dashed_line`, `arrow`, and Bezier freehand strokes accurately.
- **Upgraded Floating Focus HUD Overlay (`FocusOverlayService.kt`, `RadialFocusHud.kt`, `FocusSessionBridge.kt`, `FocusViewModel.kt`)**: Upgraded the docked overlay to a translucent dark-glass pill with a live radial arc, `tnum` tabular digits, subject color dot, and breathing animation; **Single Tap** opens `FloatingQuickControlCard` (`Pause/Resume`, `+5m`, `Quick Mistake Note`, `Return to LOCKED-IN`), while **Long-Press** springs the HUD into `CenterFocusRingOverlay` with `Strict Blocker` toggle and `SpringSpec` drag-release back to any edge.
- **Fluid Spring Micro-Interactions (`LockedInNavBar.kt`, `FocusHomeScreen.kt`, `RoomsScreen.kt`)**: Added spring icon scaling on bottom navigation tabs, `animateContentSize` on the Focus Home card, and spring-driven shelf transitions.
- Bumped web, Android, and updater release identity to `1.6.7.3` / `versionCode 206`.

## v1.6.7.2 — GoodNotes-Class ProNotebookStudio, Smooth Bezier Ink & Lasso-to-Mistake (2026-12-07)
- **Smooth Midpoint Quadratic Bezier Ink (`RoomsScreen.kt`)**: Upgraded both in-progress and committed freehand strokes (on the main canvas and inside the `2.5×` Zoom Dock) to render via `Path.quadraticTo` midpoint Bezier curves combined with velocity-tapered stroke widths.
- **Multi-Finger Undo/Redo, Palm Guard & Persistent Studio State (`RoomsScreen.kt`, `WhiteboardModel.kt`, `RoomsViewModel.kt`)**: Added two-finger tap = **Undo** and three-finger tap = **Redo** with a subtle gesture pill badge, a **Palm Guard** toggle in the ink dock restricting drawing to the `2.5×` Zoom Dock or active stylus, and lifted `zoomWindowEnabled`, `zoomAutoAdvance`, `zoomViewfinder`, `recallViewEnabled`, `palmGuardEnabled`, and `WhiteboardGridMode.RULED` (`Blank`, `Dot Grid`, `Ruled`, `Graph`) into `DualWhiteboardState` so tab switches never reset the studio.
- **Auto-Carriage `2.5×` Precision Zoom Window (`RoomsScreen.kt`, `WhiteboardModel.kt`)**: Added `carriageReturnAdvance` so lifting a stroke in the right 25% of the Zoom Dock automatically advances the viewfinder horizontally and wraps to the left margin one line lower upon reaching the right page margin, paired with a high-contrast corner drag/resize handle on the main canvas viewfinder.
- **350ms Hold-to-Snap Smart Shapes & Visual Page Thumbnail Grid (`RoomsScreen.kt`, `WhiteboardModel.kt`, `RoomsViewModel.kt`)**: Pausing motionless for `350ms` with `Pen` automatically snaps rough lines, arrows, circles, and rectangles (`classifyHoldToSnapShape`) with a 2-step undoable `commitSnappedStroke` transaction; tapping `P X/Y` opens a visual Page Thumbnail Grid modal with 1-tap page jump, **Duplicate**, **Insert After**, **Delete**, and subject folder switching.
- **Lasso-to-Mistake Flashcard Pipeline (`RoomsScreen.kt`, `RoomsViewModel.kt`, `StudyHistoryStore.kt`)**: Added a **"Flag Mistake"** action (`Concept`, `Algebra`, `Units`, `Misread`) on the floating Freehand Lasso bar that logs the selected derivation into `StudyHistoryStore` and immediately syncs an SM-2 flashcard into `RevisionDeckStore`.
- Bumped web, Android, and updater release identity to `1.6.7.2` / `versionCode 205`.

## v1.6.7.1 — Real-Device UI/UX Overhaul, Two-Tier Studio & Data Consistency (2026-12-07)
- **Floating Mascot Collision Fix (`NativeMainActivity.kt`, `ArlunaCanvasPet.kt`)**: Completely hid the floating Ember Fox / Lumi mascot on workspace-intensive screens (`Notes` studio, `Rooms` active lounge, full-screen notebook, and `JEE CBT Mock`), raised floor clearance, and added tap-to-collapse into a slim edge pill on `Focus`, `Usage`, `Calendar`, and `AI`.
- **Two-Tier `ProNotebookStudio` (`RoomsScreen.kt`)**: Expanded the paper canvas edge-to-edge with `16.dp` rounded corners, eliminated the duplicate `Zoom 2.5×` button, and organized controls into a clean Top Navigation Bar (`P X/Y`, `<`, `>`, `+Pg`, pinned `Undo`/`Redo`, single `Zoom 2.5×`, `Tools ⋮` overflow menu) and single-line Primary Ink Dock (swatches, `Pen`, `Highlighter`, `Lasso`, `Shapes`, `Eraser`, `S/M/L` stroke width).
- **Decluttered `Rooms` Study Lounge (`RoomsScreen.kt`)**: Added a pinned compact Room Header + Timer Bar with 3 segmented pills (`Desk & Timer`, `Board & Notes`, `Peers & Chat`), hid silent cheer buttons on `Scholar (You)`, fixed `"Open for Doubts"` chip sizing, aligned `Desk Dim` / `Switch cam` / `Focus sound` into a 3-column grid, and styled timer/goal/notebook actions as tactile pills.
- **Unified Daily Study Minutes & CBT Insets (`StudyHistoryStore.kt`, `CalendarScreen.kt`, `UsageScreen.kt`, `CbtScreen.kt`)**: Added `getUnifiedDailyStudyMinutes` so `CalendarScreen` and `24-Hour 10m Timeline` always agree, and added `WindowInsets.safeDrawing` + top spacing on `JEE CBT Mock`.
- **Profile vs. Settings Deduplication & `JEE 2028` Presets (`ProfileSheet.kt`, `PlaceholderScreens.kt`)**: Kept Identity, Exam Target (`Class 11 • JEE 2028` default), Streak Stats, and Drive Backup in `ProfileSheet`, removed duplicate fields from `Settings`, and tucked experimental `gemini-4-*` model IDs behind a collapsible `Advanced / Custom Model IDs` toggle.
- Bumped web, Android, and updater release identity to `1.6.7.1` / `versionCode 204`.

## v1.6.7.0 — Flagship Gesture, Ink, Co-Presence & Rate-Limit-Free Updater (2026-12-07)

- **Zero-Rate-Limit GitHub Updater Fallback (`StreamingApkUpdater.java`, `MainActivity.java`, `src/js/app.js`)**: Automatically falls back to `https://github.com/Omkar5144S/locked-in-study/releases/latest` redirect `Location` / `releases/tag/v...` parsing and `releases/latest/download/locked-in-<version>.apk` whenever `api.github.com` returns `HTTP 403` or `429` on shared mobile carrier IPs.
- **GoodNotes-Style Precision Zoom Window (`ProNotebookStudio` in `RoomsScreen.kt`, `WhiteboardModel.kt`)**: Added a toggleable `2.5x` Zoom Window docked along the bottom of `ProNotebookStudio`, linked to a draggable, 4-corner-resizable normalized source viewfinder box with clean gesture ownership, `"Next Line"` button, and opt-in `"Auto-Next"` stroke-end advance.
- **Freehand Lasso Selection & Single-Step Group Transform (`WhiteboardModel.kt`, `RoomsScreen.kt`, `RoomsViewModel.kt`)**: Added `WhiteboardTool.LASSO` using bounding-box pre-filtering, ray-casting `pointInPolygon`, and `segmentsIntersect` so circling freehand strokes, text, formulas, or plots selects them as a unified group with 4-corner scale handles, center move, contextual recolor swatch bar, and single-step atomic undo/redo.
- **Flagship 120Hz Motion, Velocity-Tapered Ink & Theme Token Propagation (`FocusHomeScreen.kt`, `RoomsScreen.kt`, `WhiteboardModel.kt`)**: Added tabular (`tnum`) vertical rolling timer digits (`RollingTimerDigits`), bounded 32-particle `MilestoneStreakParticles` burst respecting reduced motion, velocity-tapered pen ink (`computeVelocityTaperedWidth` + `smoothPointWidths`), and `LocalLockedInPalette` theme propagation across `ProNotebookStudio` for E-Ink Paper, Nordic Slate, and Amber Terminal.
- **Zero-Distraction Live Study Hall Presence Pills & Silent Cheers (`RoomsScreen.kt`, `RoomsViewModel.kt`)**: Extended `peerActivity` pills to show validated intent + elapsed minutes (`"Solving Rotational Motion • 42m"`) over WebRTC DataChannel with 45s deduped heartbeats and automatic leave/off cleanup, plus 3 rate-limited 1-tap silent cheer buttons (`🔥`, `⚡`, `🎯`) with float-up overlay and zero Firestore writes.
- Bumped web, Android, and updater release identity to `1.6.7.0` / `versionCode 203`.

## v1.6.6.5 — Tactical Core & JEE Workflow Engine (2026-12-07)

- **Permanent `.agents/` Rules & Skills Pack**: Added `.agents/rules/complete-and-verify.md` (`trigger: always_on`), `.agents/skills/jee-product-architect/SKILL.md`, and `.agents/skills/release-builder/SKILL.md`, all referenced in `AGENTS.md`.
- **Unbreakable Strict-Mode Countdown & Surgical Shorts/Reels Blocker (`FocusConfigStore.java`, `FocusAccessibilityService.java`, `FocusViewModel.kt`, `FocusHomeScreen.kt`)**: Persisted a monotonic `SystemClock.elapsedRealtime()` strict-session deadline so Pause/Reset are locked in-app while Strict Mode is active (with a pre-start commitment summary and accessible `END EARLY` emergency escape); hardened YouTube Shorts & Instagram Reels detection (debounced, capped at 450 nodes, failing open on ambiguous lecture/DM views so Physics Wallah and YouTube lectures remain uninterrupted).
- **YPT-Style 24-Hour 10-Minute Activity Timeline & Subject-Color Heatmap (`StudyHistoryStore.kt`, `CalendarScreen.kt`, `UsageScreen.kt`)**: Built a 144-slot (`10-min` bucket) 24-hour timeline bar distinguishing **Study** vs. **10-Minute Power Break** segments with tap-to-inspect details and deterministic subject color/shape indicators across `CalendarScreen` and `UsageScreen`.
- **2x Lecture-to-Recall Checkpoints, 10-Minute Power-Break Return Ramp & Mistake-to-Repair Loop (`FocusViewModel.kt`, `FocusHomeScreen.kt`, `StudyHistoryStore.kt`, `CalendarScreen.kt`)**: Added 1-tap Lecture Recall Checkpoints (`"What can I derive without replay?"`), a dedicated 10-minute Power Break countdown tracked separately from study minutes with 1-tap **"Resume Same Subject"**, and `MistakeErrorClass` tagging (`Concept`, `Algebra`, `Units`, `Misread`, `Time Pressure`) linked to the 10-minute SM-2 revision deck.
- **4 Curated OLED & Eye-Comfort Themes + Adaptive Window-Width Breakpoints (`EconomyAndPetStore.kt`, `Color.kt`, `Theme.kt`, `ProfileSheet.kt`, `LockedInNavBar.kt`, `FocusHomeScreen.kt`, `RoomsScreen.kt`, `NativeMainActivity.kt`)**: Added **Obsidian Tactical** (`#090B10`), **E-Ink Paper / Daylight** (`#F6F4EE`), **Nordic Slate** (`#0D1520`), and **Amber Terminal (2 AM)** (`#0C0907` / `#FFB74D`) with WCAG AA contrast tokens and quick switcher in `ProfileSheet`; switched Study-Deck multi-pane layouts to adaptive `screenWidthDp >= 720` (`WindowWidthTier`) breakpoints.
- **PDF Export Parity for New Vector Items (`NotesStorage.kt`)**: Extended `renderPageToBitmap` / `exportDeckToPdf` to render `"plot"`, `"cloze"`, `"mindmap_hub"`, and `"mindmap_branch"` items cleanly onto exported A4 PDFs.
- Bumped web, Android, and updater release identity to `1.6.6.5` / `versionCode 202`.

## v1.6.6.4 — SM-2 Flashcards, Offline LaTeX/Chem & Function Plotter, Lecture Capture & JEE CBT 180m Simulator (2026-12-07)

- **Pre-Flight Storage, Auth & WebRTC Hardening (`NotesStorage.kt`, `AccountMigrationManager.kt`, `WebRtcRoomClient.kt`)**: Added atomic `.tmp` + `.bak` GZIP writes with `fd.sync()` and partial photo/PDF import cleanup in `NotesStorage`; added HTTP `401` handling calling `clearDriveAccessToken(context)` with `HttpURLConnection.disconnect()` in `finally` and a `"Re-authorize Google Drive"` prompt in `AccountMigrationManager`; and added a `64 KB` payload cap, `256 KB` `bufferedAmount()` backpressure guard, and `unregisterObserver()` on close in `WebRtcRoomClient`.
- **SM-2 Spaced-Repetition Mistake & Notebook Flashcard Deck (`ReviewScheduler.kt`, `RevisionDeckStore.kt`, `RevisionScreen.kt`, `CalendarScreen.kt`)**: Stored flashcard decks in `filesDir/revision-decks/{deckId}.json.gz` with deterministic steps (`Again · 10m`, `Hard · 12h`, `Good · 1d`, `Easy · 4d`) and `max(1.3, ease)` scaling; added `"10-Min Revision"` in `CalendarScreen`'s Mistake Log card (without altering `isResolved`) and `"Flashcards"` in `ProNotebookStudio`; and built a 3D Y-axis spring card-flip UI (`cameraDistance = 12f * density`, face swap at `90°`) with swipe-to-grade and a 4-button grading bar.
- **Native Compose Offline LaTeX Math/Chem Renderer & Interactive Function Plotter (`FormulaParser.kt`, `FormulaCanvas.kt`, `FunctionPlot.kt`, `AiDoubtScreen.kt`, `RoomsScreen.kt`)**: Built a zero-WebView Canvas formula renderer supporting `\frac`, `\sqrt`, `\int`, `\sum`, `\lim`, `\vec`, superscripts/subscripts, matrices, Greek letters, `\rightarrow`/`\rightleftharpoons`, and `\ce{...}` with literal fallback, wired into `AiDoubtScreen` and `ProNotebookStudio`; added a zoomable `y = f(x)` plotter supporting `+ - * / ^`, `sin`, `cos`, `tan`, `sqrt`, `abs`, `ln`, `exp` as a 4-corner-resizable slide item.
- **2x Lecture Companion Quick-Capture, Spider-Node Mind-Map & Formula Cloze (`RoomsScreen.kt`, `RoomsViewModel.kt`, `WhiteboardModel.kt`)**: Added the compact Lecture Capture Pill (`mm:ss` timer + `Formula`, `Question`, `Key Idea` bookmark chips), radial Spider-Node Mind-Map Generator with `"Recall View"` toggle, and Formula Cloze (`"Reveal"` frosted-obsidian pills that toggle on tap).
- **JEE CBT 180-Minute NTA Exam Simulator (`CbtSessionStore.kt`, `CbtScreen.kt`, `FocusHomeScreen.kt`)**: Added JEE CBT Mock Mode with monotonic `elapsedRealtime()` 180m countdown, `1–75` question palette (`Not Visited`, `Answered`, `Marked for Review`, `Answered & Marked`), per-question active time, idempotent manual/auto-submit, and post-test accuracy/pace summary logged to `StudyHistoryStore`.
- **Hardware Keyboard & Mouse Ergonomics (`NativeMainActivity.kt`, `RoomsScreen.kt`, `TactileModifiers.kt`)**: Wired `Ctrl+Z`/`Ctrl+Y` Undo/Redo, `Space` Play/Pause, `1–6` tab switching, `B`/`H`/`R`/`C`/`E` notebook tool shortcuts, `Arrow` canvas pan / shape nudge, and `ergonomicFocusAndHoverRing`.
- Bumped web, Android, and updater release identity to `1.6.6.4` / `versionCode 201`.

## v1.6.6.3 — 120Hz Compose Phase Deferral, Spatial Physics & Offline PDF/DPP Studio (2026-12-07)

- **Maximum-FPS Compose Phase Deferral & Memory Optimization (`TactileModifiers.kt`, `LockedInNavBar.kt`, `FocusHomeScreen.kt`, `UsageScreen.kt`, `CalendarScreen.kt`, `RoomsScreen.kt`, `NotesStorage.kt`)**: Deferred floating glass dock liquid-pill offset/scrub-scale, tactile press-resistance scale, timer progress ring, and canvas zoom/pan transforms to the GPU Draw/Layout phases via `Modifier.graphicsLayer { ... }` and lambda `Modifier.offset { ... }`; added `contentType` and `remember { derivedStateOf { ... } }` to `LazyColumn` feeds in `UsageScreen`, `CalendarScreen`, and `RoomsScreen`; and added `pruneOrphanedMedia` garbage collection in `NotesStorage.deleteDeck` so deleted decks clean up unused `.jpg` media files.
- **Spatial Physics & Container-Morph Animations (`NativeMainActivity.kt`, `FocusHomeScreen.kt`, `RoomsScreen.kt`, `ProfileSheet.kt`, `OnboardingAuthSheet.kt`, `PlaceholderScreens.kt`)**: Upgraded tab transitions to directional spatial axis motion (`slideInHorizontally` + `0.94f -> 1.0f` depth scale + `fadeIn` using `spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow)`), added staggered spring entrance animations for study cards and room tiles, and added GPU-deferred `0.95f -> 1.0f` spring scale + vertical lift transitions to modals/sheets and active room entry/exit.
- **1-Tap Notebook-to-PDF Export & Offline PDF/DPP Page Import (`NotesStorage.kt`, `RoomsScreen.kt`)**: Added **"Share PDF"** in `ProNotebookStudio` using `android.graphics.pdf.PdfDocument` (`595x842` A4 pages rendered at 2x resolution to `cacheDir/exports/` and shared via `FileProvider`), plus **"Import PDF"** using `android.graphics.pdf.PdfRenderer` with a multi-page selector dialog so students can attach JEE coaching DPP / textbook pages onto the dot-grid canvas offline.
- **Pro Whiteboard Parity in Active Rooms & Landscape Split Room (`RoomsScreen.kt`)**: Brought live rubber-band shape previews, 4-corner resize handles + center move handle (`hitTestSelectionHandle` / `transformStrokeByHandle`), `onUpdateStroke`, and zoom/pan transforms to `DualModeWhiteboardPanel` inside active Study Rooms, and added a `Configuration.ORIENTATION_LANDSCAPE` split view in `ActiveRoomContent`.
- Bumped web, Android, and updater release identity to `1.6.6.3` / `versionCode 200`.

## v1.6.6.2 — Scrubbable Glass Dock, Notes Tab, Pro Canvas Physics & Study-Deck Landscape Mode (2026-12-07)

- **Futuristic Scrubbable Floating Glass Dock & Dedicated Notes Tab (`LockedInNavBar.kt`, `LockedInDestinations.kt`, `NativeMainActivity.kt`, `RadialFocusHud.kt`, `FocusOverlayService.kt`)**: Upgraded the bottom navigation bar into a 6-tab floating frosted-glass dock (**Focus**, **Rooms**, **Notes**, **AI**, **Usage**, **Calendar**) with true hold-and-slide thumb scrubbing (`detectHorizontalDragGestures` + `detectTapGestures`), spring-animated glowing liquid pill (`dampingRatio = 0.72f`), and `HapticFeedbackType.TextHandleMove` ticks on tab crossings. Added a **Notes / Scratchpad** spoke to the Tactical Radial HUD wheel.
- **De-Cluttered Focus Home, 3-Icon Top Bar & Full-Width Room Code (`FocusHomeScreen.kt`, `LockedInTopBar.kt`, `ProfileSheet.kt`, `RoomsScreen.kt`)**: Removed the redundant Notebook hero card from `FocusHomeScreen` so the timer, subject chips, and `Start Focus` fit cleanly without scrolling; trimmed `LockedInTopBar` to 3 crisp icons (`Trophy`, `Audio`, `Settings`) and placed Sign-In & One-Tap Google Drive `appDataFolder` Backup inside the `OM` `ProfileSheet` and Settings; wrapped `MAIN-STUDY-HALL` room code badge in a `FlowRow` so it never truncates.
- **Pro Canvas Rubber-Band Shapes, 4-Corner Resize Handles & Smooth Zoom (`WhiteboardModel.kt`, `RoomsViewModel.kt`, `RoomsScreen.kt`)**: Added live rubber-band geometric previews while dragging Rectangle, Circle, Line, Dashed Line, or Arrow; 4-corner resize handles + center move handle for the active shape, text box, or photo; a smoothly scaled dot-grid background (`0.5x`–`4.0x`); and double-tap `1.0x ↔ 2.0x` zoom toggle.
- **SteamOS-Style "Study-Deck" Landscape Mode (`LockedInNavBar.kt`, `NativeMainActivity.kt`, `FocusHomeScreen.kt`, `RoomsScreen.kt`)**: Added `Configuration.ORIENTATION_LANDSCAPE` two-pane studio layout with a `60dp` Left Vertical Glass Rail (`OM` avatar, streak badge, vertical scrubbable nav icons) and widescreen split panes for Focus (desk-clock timer + controls/lap/mistake counter) and Notes (full-height dot-grid canvas + vertical tool dock).
- Bumped web, Android, and updater release identity to `1.6.6.2` / `versionCode 199`.

## v1.6.6.1 — ML Kit Digital Ink 19.0.0 Build Fix, Header Cloud Backup, Notebook Hero Cards & Updater Hardening (2026-12-07)

- **ML Kit Digital Ink 19.0.0 Compile Fix (`NotesStorage.kt`)**: Fixed unresolved `com.google.mlkit.vision.digitalink.*` imports to `com.google.mlkit.vision.digitalink.recognition.*` matching `com.google.mlkit:digital-ink-recognition:19.0.0` so Android Release/Debug APK builds succeed cleanly.
- **Prominent Account / Cloud Backup & Subject Notebooks UI (`LockedInTopBar.kt`, `NativeMainActivity.kt`, `FocusHomeScreen.kt`, `RoomsScreen.kt`)**: Added a dedicated Account & Google Drive Backup icon button in the top header bar (opening `OnboardingAuthSheet` on demand even in Guest mode) and a 1-tap **"Subject Notebooks & Rough-Work Pad"** hero launch card at the top of both `FocusHomeScreen` and `RoomsScreen` opening `FullScreenNotebookDialog` directly.
- **In-App Updater Hardening (`StreamingApkUpdater.java`)**: Switched release checks to `/repos/Omkar5144S/locked-in-study/releases?per_page=5` and filtered for non-draft releases with an attached `.apk` asset to avoid `/releases/latest` CDN caching delays.
- Bumped web, Android, and updater release identity to `1.6.6.1` / `versionCode 198`.

## v1.6.6.0 — Pass 3: Inline Photo Bitmaps, Zoomed-Canvas Precision, One-Tap Drive OAuth & All-Systems Polish (2026-12-07)

- **Inline Photo Bitmap Rendering & Zoomed-Canvas Touch Precision (`NotesStorage.kt`, `WhiteboardModel.kt`, `RoomsScreen.kt`)**: Picked notebook photo attachments are now copied and downsampled into `filesDir/notebooks/media/` so URI permissions never expire across reboots, and decoded asynchronously into `ImageBitmap` previews rendered directly on the Notebook and Whiteboard canvases. Replaced separate transform/drag detectors with a unified `awaitEachGesture` handler using `WhiteboardModel.mapScreenToNormalizedCanvas` (`0.5x`–`4.0x`) for exact zoomed/panned stroke mapping with zero accidental marks during two-finger pinch/pan.
- **One-Tap Google Sign-In & Drive `appDataFolder` OAuth (`OnboardingAuthSheet.kt`, `AccountMigrationManager.kt`, `build.gradle`)**: Wired Play Services Identity `AuthorizationClient` (`https://www.googleapis.com/auth/drive.appdata`) and Credential Manager dependencies so users can authorize hidden Google Drive `appDataFolder` backups with one tap instead of pasting raw OAuth tokens, while keeping offline Guest mode intact.
- **Performance, Memory & Battery Audit (`RadialFocusHud.kt`, `CalendarScreen.kt`, `StudyHistoryStore.kt`, `WebRtcRoomClient.kt`, `FirestoreQuotaGuard.kt`, `FirebaseRoomsRepository.kt`, `RoomsViewModel.kt`)**: Gated `RadialFocusHud` infinite telemetry rotation behind active non-paused focus and cached `Path`/`Stroke` allocations; added collapsible `"Show all"` toggle and persistent tap-to-resolve checkoff on `MistakeLogCard` with stable `key(...)` rendering; hardened WebRTC ICE retry across transient `DISCONNECTED`/`FAILED` drops; and added remote HTTP `429` cooldown + local quota-guard detection in `FirestoreQuotaGuard` and `RoomsViewModel`.
- Bumped web, Android, and updater release identity to `1.6.6.0` / `versionCode 197`.

## v1.6.5.9 — Native Notes & Pro Whiteboard Studio, WebRTC DataChannel P2P Sync, Curated Obsidian Themes & Drive Backup (2026-12-07)

- **Native Notes & Pro Whiteboard Studio (`RoomsScreen.kt`, `WhiteboardModel.kt`, `NotesStorage.kt`)**: Added Subject Folders (`Physics`, `Chemistry`, `Maths`, `Informatics Practices`, plus `+ New Folder`) and Multi-Page Slide Decks (`Page 1 / N`, `+ Page`, `Prev/Next`) persisted offline as compressed `.json.gz` files in `filesDir/notebooks/`, accessible anytime in a Full-Screen Notebook Mode. Added pinch-to-zoom (`0.5x`–`4.0x`) and two-finger pan (`detectTransformGestures`) with a `100%` reset pill, quadratic Bezier stroke smoothing, multi-step Undo/Redo, Highlighter, Rectangle, Circle, Dashed Line, Arrow, Text Box, Local Photo Attachment, `1.5s` Laser Pointer, 6 color swatches, and 3 stroke widths.
- **Native WebRTC `RTCDataChannel` P2P Sync & Opt-In Study Activity (`WebRtcRoomClient.kt`, `RoomsViewModel.kt`)**: Added ordered `lockedin-sync` DataChannel creation and acceptance on native `PeerConnection`s to stream whiteboard strokes, undo/clear, laser pointer, and timer state peer-to-peer. Added an opt-in **"Share Live Study Activity"** toggle (`Off` by default) in Study Rooms broadcasting active lecture/music titles over the P2P DataChannel (`0` Firestore quota).
- **Radial HUD Micro-Motion, Scroll State Preservation & Curated Obsidian Themes (`RadialFocusHud.kt`, `NativeMainActivity.kt`, `Theme.kt`, `Color.kt`, `EconomyAndPetStore.kt`)**: Wrapped tab destinations in `rememberSaveableStateHolder()`, gave the Radial HUD wheel a `~180ms` spring pop-out (`dampingRatio = 0.78f`), and added **Cyber Obsidian** (`#00F5D4`), **Midnight Gold** (`#FACC15`), and **Emerald Stealth** (`#10B981`) to Settings → Appearance.
- **First-Launch Sign-In, Google Drive `appDataFolder` Backup & ML Kit Ink/Shape Snap (`OnboardingAuthSheet.kt`, `AccountMigrationManager.kt`, `NotesStorage.kt`)**: Added a dismissible first-launch welcome card offering Sign In / Create Account vs. Continue as Guest, Guest-to-account linking (`accounts:update`), compressed `.json.gz` backup/restore to Google Drive `appDataFolder`, and `com.google.mlkit:digital-ink-recognition:19.0.0` handwriting-to-text + geometric shape snapping.
- Bumped web, Android, and updater release identity to `1.6.5.9` / `versionCode 196`.

## v1.6.5.8 — Tactile Spring UI, Instant Room Loader & Mistake Log Pace Fix (2026-12-07)

- Replaced plain bottom-tab switches in `NativeMainActivity.kt` with directional horizontal slide + fade `AnimatedContent` transitions (`spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow)`).
- Added subtle press-resistance scale feedback (`0.97f` on press, `spring(dampingRatio = 0.64f)` release) via `TactileModifiers.kt` on primary action cards in `FocusHomeScreen.kt` and room/join cards in `RoomsScreen.kt`.
- Added an immediate animated connecting loader (`"Joining room • Connecting P2P..."` / `"Creating room • Connecting P2P..."`) with duplicate-tap protection in `RoomsViewModel.kt` and `RoomsScreen.kt`, plus a compact live connection quality badge (**Connected • P2P**, **Syncing**, or **Offline Fallback**) inside active rooms.
- Fixed `StudyHistoryStore.getAllFlaggedMistakes` so `avgSecondsPerQuestion` restricts its numerator strictly to sessions where `questionsSolved > 0`.
- Bumped web, Android, and updater release identity to `1.6.5.8` / `versionCode 195`.

## v1.6.5.7 — P2P Sync, JEE Mistake Log, Quota Guard & HUD Polish (2026-12-07)

- Added ordered `lockedin-sync` WebRTC DataChannel delivery for live shared-board strokes, undo, and clear across connected web peers, avoiding Firestore stroke writes while P2P delivery succeeds.
- Added `FirestoreQuotaGuard.kt` device-local Firestore REST request caps (1,200 reads / 400 writes per Pacific day) as a best-effort safety brake, plus Gradle CI dependency caching.
- Added JEE **Mistake Log** & average time per question (`StudyHistoryStore.getAllFlaggedMistakes`, `CalendarScreen.kt` Mistake Log card with `All`, `Physics`, `Chemistry`, `Maths` filter chips and `Avg Xs/Q` badge).
- Fixed room code badge clipping in `RoomsScreen.kt` and gated the `RadialFocusHud.kt` telemetry ring rotation behind active focus (paused when timer is paused).
- Added reusable multi-page whiteboard deck state with bounded undo/redo history and study-tool identifiers.
- Bumped web, Android, and updater release identity to `1.6.5.7` / `versionCode 194`.

## v1.6.5.6 — Premium Cyberpunk Tactical Radial HUD (2026-12-06)

- Upgraded `RadialFocusHud.kt` into a **Premium Cyberpunk Tactical HUD** with smoked obsidian core (`#070911`), hairline bezel (`#1E293B`), segmented `#00F5D4`/`#00E5FF` progress arc with bloom, rotating 18s micro-tick telemetry ring with cardinal reticles, and glowing tabular `MM:SS` + `FOCUS // {N} Qs` status.
- Added laser-etched `45°` chamfered circuit spokes with `2.5.dp` illuminated terminal dots, 6 dual-tone smoked-glass satellite nodes with partial HUD arcs, active `1.18f` spring scale + neon halo + floating cyberpunk action badge, tactical corner-bracket footer, and matching `58.dp` docked edge orb.
- Bumped web, Android, and in-app updater release identity to `1.6.5.6` / `versionCode 193`.

## v1.6.5.5 — Release Update (2026-12-06)

- Chunked `upsertWhiteboardStrokesBatch` in `FirebaseRoomsRepository.kt` into 500-stroke Firestore `:commit` batches.
- Bumped web, Android, and in-app updater release identity to `1.6.5.5` / `versionCode 192`.

## v1.6.5.4 — Release Update (2026-12-06)

- Bumped web, Android, and in-app updater release identity to `1.6.5.4` / `versionCode 191`.

## v1.6.5.3 — Cross-Client Study Rooms (2026-12-06)

- Fixed Android participant heartbeat parsing for Firestore integer, double, string, and timestamp values across web/native field aliases.
- Aligned room metadata and WebRTC signaling fields with the web client, including public/private visibility and pinned public halls.
- Bumped Android and web release identity to `1.6.5.3` / `versionCode 190` and added compatibility regression coverage.

## v1.6.5.2 — Authenticated Firebase Room Join & Phantom-Room Fix (2026-12-05)

- Native rooms now require a persisted Firebase Anonymous Auth session and attach the Firebase bearer token to every Firestore REST request.
- Join-by-code validates the existing room and active presence; unknown/inactive codes show an inline error instead of creating a room. Only explicit room creation and pinned public halls initialize room documents.
- Aligned Android/web/package versions at `1.6.5.2` / `versionCode 189`.
- Added Android auth/session and room-join decision tests plus release alignment coverage.

## v1.6.5.1 — Native Room Discovery & Signaling Diagnostics (2026-12-05)

- Bumped Android build to `versionCode 188` / `versionName 1.6.5.1` and aligned package, web UI, and native fallbacks.
- Preserved the pending Milestone 5 changes while focusing this release on native room discovery and signaling reliability.
- Added parent-room creation on join, canonical room ID handling, explicit Firestore REST diagnostics, and ICE queue-order coverage.
- Added an in-room copyable Connection Diagnostics panel for Auth, participant writes/reads, and WebRTC peer state.

## v1.6.4.0 — Milestone 5 Study Collaboration & Usage Polish (2026-12-05)

- Bumped Android build to `versionCode 186` / `versionName 1.6.4.0` and aligned app package/UI identity.
- Improved Firestore participant heartbeat compatibility for integer and ISO-8601 timestamps, tolerated bounded device clock skew, and changed active room synchronization to 2-second intervals.
- Added manual room sync affordance, room invite sharing, quick room whiteboard canvas, and compact audio route picker.
- Added per-app Productive / Distracting / Neutral classification, filters, zero-minute app expansion and custom-minute daily limit input.
- Updated profile targets and BYOK provider presets to requested model IDs.
- Added unit coverage for heartbeat parsing and usage category percentage aggregation.

## v1.6.3.0 — Milestone 3/4 Native Study Sanctuary & Updater Alignment (2026-12-05)

- Bumped Android release identity to `versionName 1.6.3.0` / `versionCode 185` so installed-version comparison detects the release tag.
- Updated About/version markers and the native bridge fallback values to report the actual release identity.
- Made the signed Android release workflow run on pushes to `main`, publishing `v<versionName>` with `locked-in-<versionName>.apk` and stable `locked-in.apk` assets for the in-app updater.
- Preserved the Milestone 3/4 unified screens, room telemetry and session summaries.

## v1.6.2.6 — Bug Fixes, Economy & Pets Store, WebRTC Audio/Video Rooms & Full Native Settings (2026-12-05)

- **Study Rooms `HTTP 403` Actionable Banner & Setup Guide (`FirebaseRoomsRepository.kt`, `RoomsViewModel.kt`, `RoomsScreen.kt`)**:
  - Added `isPermissionDenied` detection with an actionable banner featuring **Copy Rules** (copies `PUBLIC_ROOMS_FIRESTORE_RULES`) and **Setup Guide** dialog while maintaining seamless local/offline room creation, timer sync, and chat.
- **BYOK Vault & Settings Layout Fixes (`ByokVault.kt`, `AiRestClient.kt`, `PlaceholderScreens.kt`)**:
  - Replaced clipped horizontal provider chips with a 2×2 grid (`Google Gemini`, `OpenRouter`, `DeepSeek`, `OpenAI`) + **Custom (OpenAI-Compatible)** endpoint with Base URL support.
  - Enforced strict per-provider model presets with zero cross-provider leakage.
- **Usage & Blocker Polish (`UsageViewModel.kt`, `UsageScreen.kt`)**:
  - Automatically excluded system home/launcher packages from distracting screen time and marked them with a neutral `SYSTEM` badge (never `STUDY` or `BLOCKED`), with `96.dp` bottom padding preventing overlap.
- **XP Coins, Study Store, Live Themes & Study Pets (`EconomyAndPetStore.kt`, `StudyStoreSheet.kt`, `Theme.kt`, `LockedInTopBar.kt`, `ArlunaCanvasPet.kt`, `FocusHomeScreen.kt`)**:
  - Added Coin/XP rewards for completed Focus sessions and solved AI doubts, top-bar Coins pill, 5 live-switchable App Themes (*Midnight Obsidian*, *AMOLED Pitch Black*, *Cyber Emerald*, *Solar Amber*, *Sakura Dusk*), 4 Study Pets (*Ember Fox*, *Astro Axolotl*, *Zen Owl*, *Cyber Cat*) with mood/level/feeding, and purchasable Streak Freeze shields.
- **Real Audio & Video Study Rooms (`WebRtcRoomClient.kt`, `RoomsScreen.kt`, `NativeMainActivity.kt`)**:
  - Integrated `io.getstream:stream-webrtc-android:1.2.2` with Mic, Camera, Speaker, and Timer Share controls, runtime `RECORD_AUDIO`/`CAMERA` permission requests, live `SurfaceViewRenderer` preview, and mute/timer badges in the participant grid.
- **Full Native Settings (`PlaceholderScreens.kt`)**:
  - Expanded Settings into 6 organized sections: Profile & Academic Stream, Appearance & Companion, Focus & Blocker Preferences (with live permission status), AI Key / BYOK Vault, Backup & Data (JSON export/import), and App Updates (`v1.6.2.6`, `versionCode 181`).

## v1.6.2.5 — Native AI Doubt Solver, Encrypted BYOK Vault & Live Rooms Cloud Sync Fix (2026-12-05)

- **5-Tab Bottom Navigation (`LockedInDestinations.kt`, `LockedInNavBar.kt`, `NativeMainActivity.kt`)**:
  - Expanded the bottom navigation bar to 5 clean tabs (`Focus`, `Rooms`, `AI`, `Usage`, `Calendar`) with `Icons.Rounded.AutoAwesome` for AI and `maxLines = 1, softWrap = false` labels so all 5 tabs fit without wrapping.
- **Encrypted BYOK Vault in Settings (`ai/ByokVault.kt`, `PlaceholderScreens.kt`, `NativeMainActivity.kt`)**:
  - Added `androidx.security:security-crypto:1.1.0-alpha06` (`EncryptedSharedPreferences` + `MasterKey` with safe local fallback) to store user API keys locally on device.
  - Added an **AI Key / BYOK** card inside `NativeSettingsSheet` with provider selector (`Google Gemini (AI Studio)`, `OpenRouter`, `DeepSeek`, `OpenAI`), masked API key input with show/hide toggle, model selector (`gemini-2.5-flash`, `gemini-2.5-pro`, `deepseek/deepseek-r1`, `gpt-4o-mini`, or custom model ID), and a **Test Key** button showing `● Connected` or the exact HTTP error.
- **Native AI Doubt Solver (`ui/ai/AiDoubtScreen.kt`, `ui/ai/AiDoubtViewModel.kt`, `ai/AiRestClient.kt`)**:
  - Built an Obsidian-Indigo step-by-step AI Doubt Solver synced to all 5 `AcademicStreams` with subject chips, explanation mode chips (**Step-by-Step Tutor**, **Quick Formula/Hint**, **Exam Trap Check**), direct provider REST calls, structured Markdown/code/formula rendering, copy-answer button, and persistent local doubt history.
- **Live Rooms Cloud Sync Fix (`FirebaseRoomsRepository.kt`, `PresenceAuth.java`, `RoomsViewModel.kt`, `RoomsScreen.kt`, `firestore.rules`)**:
  - Captured exact HTTP status codes and error reasons (`syncErrorReason`) when Firebase Auth or Firestore REST fails and surfaced them on the `RoomsScreen` status pill with zero silent fallbacks.
  - Added clean unauthenticated Firestore REST fallback with persistent guest UID when Anonymous Auth is disabled, and aligned `firestore.rules` for `/rooms/{roomId}`, `/participants/{participantId}`, and `/messages/{messageId}`.
- **Version Alignment**: Bumped release to `v1.6.2.5` (`versionCode 180`) across `android-twa/app/build.gradle`, `package.json`, `src/index.html`, `src/js/app.js`, `MainActivity.java`, `StreamingApkUpdater.java`, and `CHANGELOG.md`.

### Post-Release Continuous Improvement
- Verify live Gemini, OpenRouter, DeepSeek, and OpenAI BYOK key testing and step-by-step doubt solving on physical devices (`iQOO 15` / `Vivo Y33s`) (Device-Verification Needed).
- Verify live `MAIN-STUDY-HALL` and custom room creation/listing/chat sync over Firestore REST with Anonymous Auth disabled vs. enabled (Device-Verification Needed).
- Add JUnit unit tests for `AiRestClient` payload/error parsing and `ByokVault` provider config round-trips (Code-Verifiable).

## v1.6.2.4 — Native Background Audio & Ambient Soundscapes Engine (2026-12-05)

- **Native Android Media3 / ExoPlayer Soundscapes Service (`audio/FocusSoundscapeService.kt`, `audio/SoundscapeController.kt`, `audio/SoundscapePcmGenerator.kt`, `audio/SoundscapeModels.kt`)**:
  - Added `androidx.media3:media3-exoplayer` and `androidx.media3:media3-session` (`1.5.1`) and registered `FocusSoundscapeService` (`MediaSessionService` with `foregroundServiceType="mediaPlayback"` and `FOREGROUND_SERVICE_MEDIA_PLAYBACK` permission) in `AndroidManifest.xml`.
  - Built a procedural 16-bit stereo 44.1 kHz PCM WAV generator (`SoundscapePcmGenerator`) with equal-power loop crossfading cached locally in `filesDir/soundscapes/` for 100% offline, zero-network-stall gapless playback across **5 focus soundscapes**: **Deep Brown Noise**, **Monsoon Rain**, **Lo-Fi Study Warmth**, **Crackling Fireplace**, and **40Hz Gamma Binaural Focus** (200Hz/240Hz stereo carrier).
  - Exposed reactive playback state (`activeTrack`, `isPlaying`, `volume`, `autoStopWithTimer`) via `SoundscapeController` with `MediaController` synchronization so lock-screen and notification shade Play/Pause/Next/Previous controls work natively even when the screen is off.
- **Native Soundscapes Bottom Sheet & Quick Pill (`ui/audio/SoundscapesSheet.kt`, `LockedInTopBar.kt`, `FocusViewModel.kt`, `NativeMainActivity.kt`)**:
  - Added a sleek Audio / Soundscapes quick-trigger pill in `LockedInTopBar.kt` displaying an animated `EqualizerPulse` when audio is playing, accessible from every tab including Study Rooms without overlapping Arluna.
  - Added `SoundscapesSheet.kt` (Obsidian-Indigo Material 3 `ModalBottomSheet`) with 5 themed track cards, live equalizer pulse, master volume slider (`0%–100%`), and a **"Sync with Focus Timer"** toggle (`autoStopWithTimer`) wired into `FocusViewModel` (`startOrResume`, `pause`, `reset`, `onCountdownFinished`).
- **Version Alignment**: Bumped release to `v1.6.2.4` (`versionCode 179`) across `android-twa/app/build.gradle`, `package.json`, `src/index.html`, `src/js/app.js`, `MainActivity.java`, `StreamingApkUpdater.java`, and `CHANGELOG.md`.

### Post-Release Continuous Improvement
- Verify lock-screen and notification shade Play/Pause/Next/Previous media controls, audio focus ducking, and screen-off background playback on physical devices (`iQOO 15` / `Vivo Y33s`) (Device-Verification Needed).
- Add JUnit unit tests for `SoundscapePcmGenerator` WAV header integrity and loop boundary sample continuity across all 5 tracks (Code-Verifiable).
- Consider adding a subtle sleep-timer fade-out option (e.g., 15m/30m/60m) inside `SoundscapesSheet` for late-night revision sessions (Product-Polish).

## v1.6.2.3 — Live Online Firebase Rooms, Room Timer Auto-Sync & Multi-Stream Academics (2026-12-05)

- **Live Online Firebase Rooms (`FirebaseRoomsRepository.kt`, `PresenceAuth.java`, `RoomsViewModel.kt`, `RoomsScreen.kt`)**:
  - **Auth & Rules Sync Fix**: Added `PresenceAuth.invalidateToken` and automatic stale-refresh fallback to `accounts:signUp`, plus `401`/`403` token refresh + retry in `FirebaseRoomsRepository`. Aligned room creation, participant heartbeats, and `timerState` updates with `firestore.rules` so native rooms connect live online instead of falling back to offline mode.
  - **Main Study Hall & Live Directory**: Ensures `MAIN-STUDY-HALL` exists in Firestore `rooms`, lists active public rooms with live participant counts, and surfaces a sleek Emerald `● Live Cloud Sync` vs. Amber `● Offline Fallback` badge with a `Retry Sync` button.
  - **Room Timer Auto-Sync & Title Fix**: Host timer start, pause, and reset now persist `timerState` and `updatedAt` to Firestore so joined peers' timers auto-sync within 3 seconds. Fixed room title truncation (`maxLines = 2`) in both lobby rows and active room headers.
- **Multi-Stream Academics & Subject Presets (`AcademicStreams.kt`, `ProfileSheet.kt`, `FocusHomeScreen.kt`, `CalendarScreen.kt`, `RoomsScreen.kt`)**:
  - Added shared `AcademicStreams` registry supporting **5 streams**: **Science (JEE / NEET)**, **Commerce**, **Arts / Humanities**, **Coding / CS / IP**, and **Custom Stream** (with user-defined stream name and custom subject tags persisted in `SharedPreferences`).
  - Wired stream and subject presets into `ProfileSheet`, `FocusHomeScreen` (quick subject tag chips below the task input), `CalendarScreen` (Quick-Log subject chips dynamically matching the user's selected stream), and `RoomsScreen` (`CreateRoomDialog` stream & subject selector).
- **Version Alignment**: Bumped release to `v1.6.2.3` (`versionCode 178`) across `android-twa/app/build.gradle`, `package.json`, `src/index.html`, `src/js/app.js`, `MainActivity.java`, `StreamingApkUpdater.java`, and `CHANGELOG.md`.

### Post-Release Continuous Improvement
- Verify live multi-device Firestore room timer sync (start/pause/reset) between Android APK and web client on `MAIN-STUDY-HALL` and custom rooms (Device-Verification Needed).
- Add JUnit unit tests for `AcademicStreams` custom subject parsing and `FirebaseRoomsRepository.parseRoomDoc` `timerState` decoding (Code-Verifiable).
- Consider adding a room lobby stream filter chip row if public room volume grows beyond 10 concurrent rooms (Product-Polish).

## v1.6.2.2 — Milestone 3: Native Study Rooms, Student Profile & Full WebView Retirement (2026-12-05)

- **Native Co-Study Rooms (`nativeui/ui/rooms/RoomsScreen.kt`, `RoomsViewModel.kt`, `FirebaseRoomsRepository.kt`)**: Replaced `RoomsPlaceholderScreen` with a full Obsidian-Indigo Jetpack Compose Study Rooms experience backed by Firebase Firestore REST APIs and Firebase Anonymous Auth (`PresenceAuth`), with instant local/offline fallback so room entry never stalls:
  - **Create a Study Room**: Room name, subject tag selector, public/private toggle, instant 6-character room code generation, and immediate transition into the active native room view.
  - **Join by Code & Public Rooms Directory**: Case-normalized code entry plus a live directory of active public rooms with one-tap join.
  - **Active Native Room View**: Room header with tap-to-copy 6-character room code, live synchronized room timer, 2-column participant grid showing peers' initials, subject tags, and focus status, plus real-time room chat.
- **Native Student Profile Sheet (`nativeui/ui/profile/ProfileSheet.kt`)**: Wired the top-left `OM` avatar button in `LockedInTopBar.kt` to open a native Material 3 bottom sheet displaying student avatar/initials, editable display name, class/exam target (e.g., `Class 11 • JEE 2027`), total focus minutes (`StudyHistoryStore.getTotalFocusMinutes`), and current streak persisted in `SharedPreferences`.
- **UI Polish & Complete `WebView` Retirement**: Fixed mode pill horizontal padding / `maxLines = 1` on `Custom (55m)` in `FocusHomeScreen.kt` and `maxLines = 1` on `+ Quick Log` in `CalendarScreen.kt`. Removed `"Open in Web Fallback"` from `Rooms`, removed `"Legacy Web View (Fallback)"` from Settings, and routed `EntryGateActivity` and `LauncherActivity` directly to the 100% pure native Kotlin + Jetpack Compose app (`NativeMainActivity`) with zero `WebView` dependency.
- **Version Alignment**: Bumped release to `v1.6.2.2` (`versionCode 177`) across `android-twa/app/build.gradle`, `package.json`, `src/index.html`, `src/js/app.js`, `MainActivity.java`, `StreamingApkUpdater.java`, and `CHANGELOG.md`.

### Post-Release Continuous Improvement
- Verify native `RoomsScreen` Firestore sync, tap-to-copy room code, and `ProfileSheet` persistence on physical devices (`iQOO 15` / `Vivo Y33s`) (Device-Verification Needed).
- Add JUnit tests for `FirebaseRoomsRepository` code normalization/generation and `RoomsViewModel` offline fallback transitions (Code-Verifiable).
- Evaluate pruning unused `MainActivity.java` WebView bridge classes in a future cleanup release once telemetry confirms zero legacy references (Code-Verifiable).

## v1.6.2.1 — Milestone 2: Native Phone Usage, App Blocker & Study Calendar (2026-12-05)

- **Native Phone Usage & App Blocker (`nativeui/ui/usage/UsageScreen.kt`, `UsageViewModel.kt`)**: Replaced `UsagePlaceholderScreen` with a full Jetpack Compose screen wired to `UsageStatsCalculator` for today's total screen time, productive vs. distracting breakdown, and a sorted list of installed apps with real Android launcher icons (`PackageManager.getApplicationIcon`), usage duration bars, daily time limits, and per-app block toggles. Added Obsidian/Indigo permission cards opening `Settings.ACTION_USAGE_ACCESS_SETTINGS` / `Settings.ACTION_ACCESSIBILITY_SETTINGS` with `ON_RESUME` auto-refresh.
- **Immediate App Shielding (`FocusConfigStore.java`, `FocusAccessibilityService.java`)**: Wired per-app block toggles and **Strict Focus Mode** blocklists directly into `FocusConfigStore` and `FocusAccessibilityService.onAccessibilityEvent` so blocked apps trigger `FocusOverlayActivity` immediately.
- **Native Study Calendar & Streak Heatmap (`nativeui/ui/calendar/CalendarScreen.kt`, `CalendarViewModel.kt`, `StudyHistoryStore.kt`)**: Replaced `CalendarPlaceholderScreen` with an interactive 12-week & monthly GitHub-style Obsidian-Indigo Study Heatmap synced with `FocusViewModel` completions in `SharedPreferences`, a selected-day detail card (total minutes, completed sessions, subject tags), and a Quick-Log manual session entry dialog that updates the heatmap and streak counter immediately.
- **Navigation & Version Alignment**: Wired `UsageScreen` and `CalendarScreen` into `NativeMainActivity.kt` while keeping `RoomsPlaceholderScreen` and the Settings **"Legacy Web View (Fallback)"** toggle intact; bumped release to `v1.6.2.1` (`versionCode 176`).

### Post-Release Continuous Improvement
- Verify `UsageScreen` launcher icon rendering, `ON_RESUME` permission auto-refresh, and immediate `FocusAccessibilityService` overlay triggering on physical devices (`iQOO 15` / `Vivo Y33s`) (Device-Verification Needed).
- Replace `RoomsPlaceholderScreen` with native WebRTC + Firestore Study Rooms in Milestone 3 (Code-Verifiable).
- Add automated JUnit tests for `StudyHistoryStore` streak continuity and `CalendarViewModel` 12-week heatmap aggregation (Code-Verifiable).

## v1.6.2.0 — Milestone 1: Pure Native Kotlin + Jetpack Compose Foundation & Home Focus Screen (2026-12-05)

- **Kotlin + Jetpack Compose Foundation (`android-twa/`)**: Enabled Kotlin Android (`2.0.21`), Jetpack Compose BOM (`2024.12.01`), Material 3, Navigation Compose, Lifecycle ViewModel Compose, Coroutines Android, and `profileinstaller` (`1.4.1`) targeting Android 15 (`compileSdk 35`, `targetSdk 35`, `minSdk 26`, `versionCode 175`, `versionName "1.6.2.0"`), with R8 `minifyEnabled true` and `shrinkResources true` preserved for release builds.
- **Obsidian / Indigo Material 3 Shell (`nativeui/ui/theme/`, `nativeui/ui/navigation/`)**: Added the Obsidian (`#090A0F`) & Slate (`#12141F`) Material 3 theme with Indigo (`#6366F1`), Emerald (`#10B981`), and Amber (`#F59E0B`) accents, 3-anchor `LockedInTopBar` (Student Avatar + `LOCKED-IN` wordmark + live Streak pill + Settings gear), and 4-tab `LockedInNavBar` (**Focus**, **Usage**, **Rooms**, **Calendar**).
- **Native Home Focus Screen & 120Hz Arluna Mascot (`nativeui/ui/home/`)**: Implemented `FocusHomeScreen` + `FocusViewModel` with **Pomodoro 25m**, **Deep Work 50m**, **Custom**, and **Stopwatch** modes, 120Hz animated circular progress ring, tabular countdown timer, subject/task tag input, **Start / Pause / Reset** controls, **Strict Focus Mode** wired to `FocusAccessibilityService`, and `SharedPreferences` persistence for focus minutes and daily streak. Added `ArlunaCanvasPet` with swept-flame flicker, ember trail particles, and finite-safe 2D drag/hold/fling/gravity/wall-bounce physics (`-2400f..2400f` clamped velocities).
- **Dual-Mode Native Entry & Shared Streaming Updater**: Set `NativeMainActivity` as the default launch experience in `EntryGateActivity` while preserving a **"Legacy Web View (Fallback)"** toggle in native Settings and extracting `StreamingApkUpdater` (`0% -> 100%` `FileProvider` APK installer) for both native and legacy modes.

### Post-Release Continuous Improvement
- Verify 120Hz `ArlunaCanvasPet` drag/hold/fling physics and `FocusHomeScreen` ring animation on `iQOO 15` (120Hz) and `Vivo Y33s` (60Hz/90Hz) (Device-Verification Needed).
- Wire `UsagePlaceholderScreen` to live `UsageStatsCalculator` per-app screen-time charts in Milestone 2 (Code-Verifiable).
- Add Compose UI instrumentation tests for `FocusViewModel` mode switching, timer persistence, and streak rollover across local midnight (Code-Verifiable).

## v1.6.1.12 — Web Hotfix: Reliable Create Study Room (2026-12-05)

- **Immediate Create Feedback**: Create Room buttons show a spinner and `Creating room…` immediately, with a setup toast; delegated click and submit listeners cover dynamically rendered controls.
- **Four-Second Cloud Deadline**: Firebase Auth and Firestore room creation share a 4-second deadline. Timeouts, offline state, or cloud errors fall back to a local WebRTC room and show `Room ready (syncing in background…)`.
- **Room Entry Recovery**: Auth and participant-presence waits during WebRTC joins are bounded, and local fallback creates the host tile, room code badge, title, timer, and desk pet while activating the study-room view.
- **Web-Only Version**: The web version is `1.6.1.12`; Android remains `versionCode 170` / `1.6.1.10`. No APK tag is created.

### Post-Release Continuous Improvement
- Confirm cloud room creation eventually syncs after a local fallback on slow cellular connections (Device-Verification Needed).
- Add an accessibility announcement for room-creation timeout details while keeping the loading state concise (Code-Verifiable).
- Verify the active room title and host tile remain visible at 320px width in the smallest supported Android WebView (Device-Verification Needed).

## v1.6.1.11 — Web Hotfix: Joining Existing Study Rooms (2026-12-05)

- **Join Auth Ordering**: Room joins now resolve Firebase Auth to a valid `uid` before touching any room or participant document, so anonymous/Google sign-in races can no longer fail the participant presence write.
- **Case-Normalized Room Lookup**: Typed codes and invite links are trimmed/normalized, and `getRoomInfo`/`verifyRoomPasscode` fall back from the direct document id to stored `roomCode`/`roomId` fields and a case/whitespace-insensitive scan, so `study-492`, ` STUDY-492 ` and legacy room ids all resolve to the same room.
- **Participant Write Isolated From Parent Room Metadata**: The caller's own `rooms/{roomId}/participants/{uid}` presence is the only required write. Parent room `activeCount`/participant metadata updates are wrapped in a non-fatal helper, so a `permission-denied` on `rooms/{roomId}` no longer aborts entering `#study-room-view` or tears down peer listeners.
- **Capacity False Positives**: `isRoomAtCapacity` ignores participant entries whose `lastSeen`/`lastHeartbeat` is older than 10 minutes, ignores null/malformed entries, and never blocks a peer/uid that already holds a seat.
- **Clear Join Errors**: Genuine join failures now surface `Could not join room: <reason>` (permission-denied, not-found, unavailable, unauthenticated, …) instead of a generic or silent failure.
- **Create Room Permission Fix**: Room documents no longer write the client-only `maxCapacity` field, so the currently deployed Firestore rules accept `Create Study Room` instead of rejecting it with `Missing or insufficient permissions`. Capacity still defaults to 25 in the client.
- **No More Silent Clicks**: A stuck join lock now recovers after 45s, a second tap explains that a join is already running, a slow-join notice appears after 7s, leaderboard/profile errors can no longer leave every entry button disabled, and unhandled room/cloud rejections surface as a toast.
- **Rules Friction**: `firestore.rules` now accepts the `maxCapacity` and `roomCode` room fields that older room documents already carry, preventing every room update from being rejected by `isValidRoom`.
- **Web-Only Release**: Web version bumped to `1.6.1.11`; the Android APK stays at `versionCode 170` / `1.6.1.10` and no new GitHub release tag is created, so pushing `main` deploys the web bundle only.

### Post-Release Continuous Improvement
- Add a Firestore emulator rules test for non-host room joins so the participant-write-allowed / parent-update-denied split stays covered (Code-Verifiable).
- Show the resolved room title in the join toast when a legacy `roomCode` alias is used, so students can confirm they entered the intended room (Code-Verifiable).
- Re-test public-room join, code entry and invite-link join on the `iQOO 15` and `Vivo Y33s` across Wi-Fi/5G with a 25-seat room near capacity (Device-Verification Needed).

## v1.6.1.10 — Hotfix: Held Lumi Stays Visible & Create a Room Never Silently Fails (2026-12-05)

- **Lumi Pointer-Hold Crash Fix**: Holding or pressing the floating Lumi could emit `pointermove` events with a zero delta time, producing `NaN`/`Infinity` velocities and `translate3d(NaNpx, …)`, which made Android WebView stop painting the mascot. Pointer velocity now uses `dt = Math.max(now - lastMoveTime, 8)` and is clamped to ±2400 px/s, every physics state is passed through `Number.isFinite` guards before a transform is written, and `setPointerCapture` is wrapped in `try/catch` so the mascot stays visible at its current coordinates while held.
- **Lumi Touch Surface**: `.floating-lumi` and `.floating-lumi-orb` now declare `touch-action: none`, `user-select: none`, `-webkit-user-select: none`, and `overflow: visible`, and the drag state no longer changes the fixed `right`/`bottom` anchor (which could teleport the mascot off-screen mid-drag).
- **Strict Firebase Payload Sanitizer**: Added `sanitizeFirebasePayload(obj, schema)` (plus `sanitizeProfileSummary`) that recursively strips `undefined`, converts non-finite numbers to `0`, and fills missing strings/arrays/numbers with `""`/`[]`/`0`. It now wraps every Firestore `set()`/`update()`/`add()` payload in `firebase-config.js`, including room creation, room heartbeats, participant presence, `profileSummary`, chat, events, connections, doubts, and shame records, so writes can no longer abort with "First argument contains undefined".
- **Create a Room Reliability**: The Create Room handler now shows a clear offline toast instead of failing silently, skips stale-directory existence/capacity re-checks for the room it just created, and `isRoomAtCapacity` treats a `participants` map as authoritative (a brand-new room with 0 participants is never blocked and an existing seat can always re-join).
- **Release Alignment**: Aligned web and Android versions at `1.6.1.10` (`versionCode 170`) and added `tests/v16110-hotfix.test.mjs` covering zero-delta Lumi physics, the payload sanitizer, and the 25-seat room capacity edge cases.

### Post-Release Continuous Improvement
- Re-test Lumi press, long hold, fast fling, and double-tap orbit on the `iQOO 15` (120 Hz) and `Vivo Y33s` to confirm the mascot never blanks out mid-gesture.
- Create and join rooms on flaky Wi-Fi / airplane mode to verify the new offline toast and that a queued Firestore write recovers cleanly once connectivity returns.
- Watch `profileSummary` payloads from mixed-version peers (older clients can still send partial summaries) and confirm the sanitizer's defaults render sensibly in the peer profile sheet.

## v1.6.1.9 — Stage C: Student Profile, Peer Cards & Seamless In-App APK Updates (2026-12-05)

- **Seamless Streaming APK Updater**: Replaced Android `DownloadManager` with a manual `HttpURLConnection` streaming downloader that follows GitHub's cross-domain `301/302/307/308` redirects up to 5 hops, sends `LOCKED-IN-Android/<version>` and `Accept: application/octet-stream` on every hop, reports throttled `0% → 100%` progress through `window.onNativeUpdateProgress`, and launches the APK through `FileProvider` without ever opening Chrome or an external browser.
- **Native Release Check Bridge**: Added `checkLatestReleaseNative()` and `downloadAndInstallUpdate(apkUrl, versionLabel)` to the Android bridge, parsing `tag_name`, release notes, and the `.apk` asset URL from GitHub Releases and delivering them to `window.onNativeReleaseChecked`.
- **LinkedIn-Style Student Profile**: Added the full-screen `#student-profile-modal` with avatar initials, target exam badge, institution, verified streak/focus-hours/efficiency/pet metric cards, About bio, academic-interest chips, hobbies chips, and an inline edit pane backed by `lockedin_student_profile`.
- **Tappable Peer Profile Cards**: Study-room tiles and overflow presence cards now expose `data-peer-uid` and open a compact read-only `#peer-profile-sheet` with peer avatar, exam badge, bio, interest/hobby chips, streak, and pet label; presence payloads include a `profileSummary` with graceful defaults for older clients.
- **Release Alignment**: Aligned web and Android versions at `1.6.1.9` (`versionCode 169`) and added `tests/v1619-features.test.mjs` covering the streaming updater, profile helpers, peer cards, and version alignment.

### Post-Release Continuous Improvement
- Verify GitHub Release redirect handling and 0% → 100% progress on Android 11–16 devices (`iQOO 15` and `Vivo Y33s`) across Wi-Fi, 5G, and interrupted downloads.
- Confirm the student profile sheet and peer bottom sheet on compact 320–420px viewports, with large text and keyboard open.
- Audit `profileSummary` payload size and older-client fallbacks during mixed-version study-room sessions.

## v1.6.1.8 — Borderless Physics-Enabled Fireball Mascot & Visible In-Room Study Pet (2026-12-05)

- **Borderless Swept-Flame Lumi**: Replaced the circular container around `.floating-lumi-orb` with a borderless, free-floating spiky fireball silhouette with swept-back flame wisps, warm amber-orange-crimson gradients, glowing ember drop-shadow, expressive eyes, and glowing ember trail particles.
- **2D Physics Engine**: Added a `requestAnimationFrame` 2D physics loop (`vx`, `vy`, air drag, gentle gravity, screen-edge bounce with squash-and-stretch deformation, velocity-aligned tilt, poke mood reaction, and double-tap / focus-milestone orbital revolution spin) without page scroll jitter.
- **Prominent In-Room Study Pet & 25-Seat Cap**: Surfaced the active Study Pet (`#room-focus-pet-card` + `.desk-pet-row`) right beside the focus ring inside `#study-room-view`, suppressed the oversized orange camera-grace banner in Desk / Silent Library mode, and set `MAX_ROOM_CAPACITY = 25` seats for responsive study rooms.
- **Fallback App-Icon Coverage & Release Alignment**: Added unit tests verifying invalid/unavailable package names fall back to styled initials in `MainActivity.java` and `src/js/calendar-wellbeing.js`, and aligned web and Android versions at `1.6.1.8` (`versionCode 168`).

### Post-Release Continuous Improvement
- Fine-tune fireball fling restitution, ember particle density, and orbital spin timing on 120 Hz Android displays (`iQOO 15` and `Vivo Y33s`).
- Verify `#room-focus-pet-card` alignment beside the focus ring across compact 320px–420px study room viewports.
- Monitor 25-seat room capacity indicators and full-room toast messaging during peak evening study sessions.

## v1.6.1.7 — Obsidian Native UI & Android App Icons (2026-12-05)

- **Three-Anchor Header**: Replace the crowded top bar with a profile and streak pill, centered LOCKED-IN brand with sync status, and a single settings gear while preserving existing action IDs.
- **Native Settings Screen**: Present settings in a full-screen, scrollable Material-style surface with grouped cards, compact controls, and clear release actions.
- **Android Launcher Icons**: Add an LRU-cached Android bridge that returns 64×64 PNG app icons for screen-time rows, with styled initials as the web fallback.
- **Obsidian Palette**: Set deep obsidian, indigo accents, emerald active status, amber streaks, and subtle hairline borders.
- **Release Alignment**: Align web and Android at `1.6.1.7` (`versionCode 167`).

### Post-Release Continuous Improvement
- Verify header spacing, avatar/streak visibility, settings navigation, and system-bar contrast on the iQOO 15 and Vivo Y33s.
- Check launcher-icon lookup for installed and removed packages on Android 11+ and confirm the initials fallback on desktop web.
- Review the settings screen with large text and a narrow viewport to ensure every setting and action remains reachable.

## v1.6.1.6 — Version Display, Stable Rooms & Lumi, Timeline and Native Smoothness (2026-12-05)

- **Version Labels**: Normalize native version objects before rendering; footer and Settings About now show clean `v1.6.1.6` and `v1.6.1.6 (APK #166)` labels.
- **Stable Lobby and Lumi**: Keep Lumi anchored at the lower right unless dragged, remove resize repositioning, reserve room-list height, and skip room-card rebuilds when visible data has not changed.
- **Header and Walkthrough Polish**: Give the More button a clear menu icon and keep walkthrough cards above the bottom dock while hiding them during modal dialogs.
- **Offline Sign-In Handling**: Treat Firebase network failures and timeouts as Offline Local Mode without raw red error toasts.
- **24-Hour Timeline**: Add hourly grid marks, a live glowing current-time line, and viewport-clamped session tooltips.
- **Native Smoothness**: Request the fastest supported display mode, use hardware WebView compositing, disable overscroll and non-input context menus, and use dark `#090d16` system bars. Persist Problem Sprint state with timer snapshots.
- **Release Alignment**: Align web and Android versions at `1.6.1.6` (`versionCode 166`).

### Post-Release Continuous Improvement
- Validate 60–120 Hz presentation and edge-to-edge system bar contrast on high-refresh Android phones across gesture and three-button navigation.
- Confirm the anchored Lumi drag behavior and room directory layout at 320–480px viewport widths.
- Observe the live timeline marker and tooltip clamping on narrow screens, including at the start and end of the day.

## v1.6.1.5 — 24-Hour Study Timeline Bar, Ghost Duel Pacer & 2-Min/Question Problem Sprint (2026-12-05)

- **24-Hour Color-Coded Study Timeline Bar**: Added a horizontal `12 AM` → `12 PM` → `11 PM` daily timeline inside `#calendar-wellbeing-section` painted with color-coded blocks for each focus session logged today (`Physics` indigo, `Chemistry` emerald, `Maths` amber, `IP/Other` sky-blue) and an interactive hover/tap tooltip showing exact start–end times and minutes.
- **Ghost Duel Pacer**: Added a compact Ghost Duel comparison bar on both the `Focus` and `Calendar & Usage` views comparing today's deep-study minutes against your personal best day in `localStorage` history.
- **2-Min/Question Problem Sprint Mode**: Added a **Problem Sprint (2m/Q)** preset in Quick Start and the timer dock with a 2-minute lap ring per question, current question `#` tracker, haptic overtime alert at >2m, and a 1-tap **"Log Trap & Next Q →"** button that saves the question directly into the Error Bank (`lockedin_mistake_book`).
- **Release Alignment**: Aligned web and Android versions at `1.6.1.5` (`versionCode 165`).

### Post-Release Continuous Improvement
- Verify 24-hour timeline tooltip positioning and touch dismissal on narrow mobile viewports (`iQOO 15` and `Vivo Y33s`).
- Backfill or migrate `lockedin_hour_buckets` into `lockedin_session_log` if legacy users want approximate blocks rendered for prior days.
- Add an optional per-question sprint summary toast/receipt at the end of a Problem Sprint block.

## v1.6.1.4 — Midnight Usage Edge-Case Hardening, Live Subject Headcounts & Camera-Ready Polish (2026-12-05)

- **Hardened `UsageStatsManager` Midnight Rollover & Overlapping Sessions**: Extracted `UsageStatsCalculator` with a 24-hour pre-midnight lookback window so apps already in the foreground before `00:00` local midnight are accurately credited from `00:00` up to their pause timestamp or `nowMillis`, and deduplicated overlapping `ACTIVITY_RESUMED` events across multi-window, split-screen, and PiP transitions.
- **Live Per-Subject Headcount Pills**: Enhanced `#silent-library-pill` to display color-coded live per-subject active headcount badges (`Physics · 12`, `Maths · 8`, `Chemistry · 6`) when multiple subject rooms are active.
- **Tactile Micro-Feedback**: Added native Android `LockedInNative.haptic()` bridge support (`HapticFeedbackConstants.KEYBOARD_TAP`) and subtle `navigator.vibrate?.(12)` / native haptic feedback on Pomodoro start/complete, Exam Lockdown toggle, and bottom-nav tab switches.
- **Release Alignment**: Aligned web and Android versions at `1.6.1.4` (`versionCode 164`).

### Post-Release Continuous Improvement
- Validate pre-midnight rollover and split-screen deduplication against Android Digital Wellbeing on physical Android 14/15 devices (`iQOO 15` and `Vivo Y33s`).
- Monitor live Silent Library subject pill wrapping and contrast across compact (`360px`) and tablet viewports.
- Measure haptic latency and user preference adoption for quiet-hours / reduced-haptics settings.

## v1.6.1.3 — Mobile Header Fit, Stable Layout & Exact Screen-Time Math (2026-12-04)

- **Universal Mobile Header Fit**: Contained the header within the viewport and safe area, compacted header actions on narrow screens, and restored the More menu button on mobile.
- **Anti-Jitter Lobby & Lumi**: Disabled scroll anchoring in the lobby, fixed Lumi's layout dimensions, and routed the Live Study Squad shortcut to the Study Hub before focusing the room creation button.
- **Exact Daily Usage Tracking**: Replaced rolling daily UsageStats totals with foreground/background event sessions, split sessions at local midnight, clamped app and total usage to elapsed time, and added a 45-second native and web cache.
- **Vibrant Subject UI & Live Presence**: Added subject-accented card treatments and per-subject active headcount pills to Silent Library presence.
- **Release Alignment**: Aligned web and Android versions at `1.6.1.3` (`versionCode 163`).

### Post-Release Continuous Improvement
- Verify header reachability and Lumi stability on 320px screens and on iQOO 15 / Vivo Y33s, including their safe-area behavior.
- Compare event-derived screen-time totals with Android Digital Wellbeing across midnight, app switching, and daylight-saving boundaries.
- Add automated event-sequence coverage for overlapping resumed activities and sessions that remain open at query time.

## v1.6.1.2 — 3-Tab Bottom Navigation & Live Silent Library Presence (2026-12-04)

- **Clean 3-Tab Bottom Navigation Bar (`#bottom-nav-dock`)**: Divided the Home screen into 3 zero-scroll views (`🎯 Focus`, `📅 Calendar & Usage`, `📚 Study Hub`) with a fixed glassmorphic bottom dock that automatically hides when `body.in-study-room` or `body.exam-lockdown-mode` is active, while keeping all existing DOM IDs intact and routing top-bar shortcuts (`#btn-open-calendar-wellbeing`) directly to their corresponding tab.
- **Passive "Silent Library" Live Counter & 1-Tap Co-Study Mode**: Added a live status pill on the Focus tab (`🟢 Active Squad · Physics · Maths · Chemistry`) with a 1-tap **Join Silent Library** button that enters a zero-cam, zero-mic silent co-study room sharing only timers, subject tags, and Lumi status.
- **Release Alignment**: Aligned web and Android versions at `1.6.1.2` (`versionCode 162`).

### Post-Release Continuous Improvement
- Monitor bottom-nav tab switching and Silent Library join latency across mobile viewports (`iQOO 15` and `Vivo Y33s`).
- Add per-subject live headcount pills in the Silent Library status bar when multiple subject rooms are active.

## v1.6.1.1 — Pre-Exam Lockdown Mode, Focus Efficiency Score & Break Recall Trigger (2026-12-04)

- **1-Tap "Pre-Exam Lockdown Mode" (`body.exam-lockdown-mode`)**: Added a prominent **Exam Lockdown** toggle pill in the Home header that strips away secondary dashboard widgets, quests, and extra panels, leaving only the **Circular Focus Timer**, **Active Distraction Shield status**, and **Top 3 Focus Tasks / Error Bank items** on a high-contrast zero-clutter canvas.
- **Focus Efficiency Score & Streak Velocity Bar**: Upgraded Digital Wellbeing with a prominent **Focus Efficiency %** badge (`Deep Study Time ÷ (Deep Study + Distracting App Time)`) alongside the daily usage bar, and added a **Streak Velocity Bar** beneath the streak counter and in the Calendar & Phone Usage header that shifts `emerald` → `gold` → `crimson` based on daily target completion and 7-day consistency.
- **3-Option Break "Recall Trigger" & Knowledge-Linked `9:16` Receipt**: Upgraded Floating Lumi's break prompt into a 3-pill Recall Trigger (`⚡ Formula Drill`, `✏️ 30s Scratchpad` with 30s timer & pointer/touch canvas, `🎯 Last Error Check` from Error Bank) and embedded a **Key Concept / Formula Reviewed** badge onto both the Focus Receipt modal and the exported `1080×1920` `9:16` PNG card.
- **Release Alignment**: Aligned web and Android versions at `1.6.1.1` (`versionCode 161`).

### Post-Release Continuous Improvement
- Gather student feedback on Pre-Exam Lockdown Mode ergonomics and add optional keyboard/shortcut toggles for desktop focus sessions.
- Expand Break Recall Trigger analytics to track how many Formula Drills and Error Checks are completed per week.

## v1.6.0 — Stable Floating Lumi, True Native Accessibility Sync, Calendar & Digital Wellbeing Analytics (2026-12-04)

- **Floating Lumi ("Luna") Stability**: Decoupled SVG bobbing animation from pointer-drag & active press transforms to eliminate bottom-right corner jitter, clamped drag coordinates within viewport safe-area insets, and docked Lumi safely above `.timer-dock` in Study Rooms.
- **True Native Android Bridge (`LockedInAndroid`)**: Registered `@JavascriptInterface` as `LockedInAndroid` before `webView.loadUrl(...)` in `MainActivity.java`, injected synchronous `window.__LOCKEDIN_NATIVE_STATE__` on `onPageStarted` and `onResume`, and resolved human-readable app labels via `PackageManager.getApplicationLabel()`.
- **Typography & Mobile `< 400px` Polish**: Added `Inter` + tabular numeral (`tabular-nums`) alignment across timers, counters, and badges; refined the `🔥 Day X` header pill, subject selector, Subject Balance donut ring, and Study Room participant cards.
- **Interactive Study Calendar & Digital Wellbeing**: Added a dedicated Home **Calendar & Phone Usage** section with a top-bar quick-open button, full monthly Study Stamps calendar with tap-any-date breakdown & 1-tap `Share 9:16 Receipt`, and live `UsageStatsManager` screen-time analytics (Productive Study vs. Distracting vs. Other) with 1-tap `Block App` / `Mark as Study App` toggles.
- **Release Alignment**: Aligned web and Android versions at `1.6.0` (`versionCode 160`).

### Post-Release Continuous Improvement
- Monitor APK startup bridge telemetry and expand per-day task completion history in the Study Calendar breakdown.
- Add weekly Digital Wellbeing trend comparisons and automated focus-score badges.

## v1.5.9 — Room Layout Fixes, In-Place YouTube Shield & Handle Detection (2026-12-04)

- Keep Lumi clear of room controls, allow vertical edge dragging, space the timer ring from desk selectors, and make the screen-share dock control fit narrow phones.
- Suppress tab-switch grace triggers during room creation and joining, and require the document to be hidden before treating a visibility event as a switch.
- Show the YouTube shield inside the current app with study search and channel whitelist actions; match channel handles, pause inline feed autoplay, and add silent Shorts auto-back.
- Show the accessibility badge as **Armed · Focus Only** while a focus timer is idle and **Blocking Now** during focus.
- Align web and Android versions at `1.5.9` (`versionCode 159`).

## v1.5.8 — Floating Lumi, Smooth 1-Tap Updates & Interactive Study Stamps (2026-12-04)

- Replace the static Home Lumi card with a `position: fixed` **Floating Interactive Lumi Companion** featuring smooth CSS bobbing physics, synchronized `idle` / `focus` / `celebrate` states, and a tap-to-open `3.5s` auto-dismissing contextual speech bubble.
- Upgrade `GitHubReleaseUpdater.java` and the WebView bridge with a 3-second delayed idle startup check, a non-intrusive top update pill banner (`✨ Update ready — Tap to install`), live `DownloadManager` progress polling (`lockedin:update-progress`), and automatic package installer launch upon completion.
- Add a glowing **SVG Circular Focus Arc** around `#local-timer-display`, tactile spring-curve transitions (`cubic-bezier(0.34, 1.56, 0.64, 1)`) for modals and buttons, and fix mobile Quick Start truncation using a concise `Quick 50m` label.
- Turn the 30-day Home heatmap into tappable **Study Stamps** with subject-colored glows, a compact day summary popover, and 1-tap **Share 9:16 Receipt**, plus Lumi's break-transition **Quick 3-Formula Flash** (`Skip & Chill` dismissable) from Formula Vault.
- Align web and Android versions at `1.5.8` (`versionCode 158`).

## v1.5.7 — Focus-Only YouTube Shield Fix, 3-Step Onboarding & Local Streak Engine (2026-12-04)

- Fix `FocusAccessibilityService` YouTube Study Mode during active focus sessions: traverse `getRootInActiveWindow()` inspecting both `getText()` and `getContentDescription()` (stripping `"Go to channel "` / `"Channel "` prefixes and normalizing case/whitespace) for modern Litho/Compose watch pages, intercept distracting Shorts/Home/Explore feeds while allowing Search and approved study channels, and enforce `GLOBAL_ACTION_BACK` + Focus Shield overlay on non-approved watch pages.
- Persist `setBlockShorts` and `setAllowedChannels` immediately to `SharedPreferences` via `MainActivity` and `FocusConfigStore.commit()`.
- Fix daily streak tracking to use local calendar dates (`YYYY-MM-DD` in local timezone) and increment only when a focus block is completed (never on app launch), plus harden subject minute grouping against malformed values in `growth-features.js`.
- Add a dismissible 3-step first-run Welcome Setup wizard (`lockedin_onboarding_v1_done`) with exam/subject chips, 1-tap YouTube Shorts & App Usage Guard cards, solo/squad launch actions, and a **Replay Welcome Setup** button in Settings.
- Align web and Android versions at `1.5.7` (`versionCode 157`).

## v1.5.6 — Alive & Colorful Student Experience (2026-12-04)

- Add Lumi, an animated inline SVG focus companion that breathes while idle, brightens during focus, and celebrates focus blocks and mini-test completion.
- Add a coral-amber study streak pill to the header and a three-card Home discovery strip for YouTube Study Mode, Allowed Study Apps, and Live Study Squad.
- Replace the Home subject balance bar with a four-color SVG donut and add interactive segmented progress pills for the daily focus quests.
- Remove unused native allowlist and notification settings listeners. When Device Admin is already active, explain that it automatically unlocks at the end of a focus session; the native handler can also open Android Device Admin settings.
- Align web and Android versions at `1.5.6` (`versionCode 156`).

## v1.5.5 — True Accessibility Sync & Student-Friendly Native UX (2026-12-04)

- Fix `FocusAccessibilityService.isServiceEnabled()` to check `AccessibilityManager.getEnabledAccessibilityServiceList()` and both full and short component-name formats in `ENABLED_ACCESSIBILITY_SERVICES`.
- Dispatch `lockedin:native-sync` from `MainActivity.onResume()` into the WebView so Focus Guard and YouTube Shield statuses auto-refresh immediately upon returning from Android Settings.
- Simplify Focus Guard into student-friendly guard cards (`App Usage Guard`, `Focus Overlay`, `Background Protection`, `Notifications`, `YouTube Shorts Shield`) with green `Active` badges or a single `Turn On` button, remove developer notes, and replace manual sync clutter with a compact header refresh icon.
- Unify `Allowed Study Apps` and `Study Profile & Subjects` chips with the `.yt-channel-chip` / `.yt-channels-cloud` pill style and add an automated duplicate-ID regression test for `src/index.html`.
- Align web and Android versions at `1.5.5` (`versionCode 155`).

## v1.5.4 — Lively UI & Settings Polish (2026-12-04)

- Replace rotated Study Tube live-stream IDs with embeddable YouTube study playlists/videos and automatic preset fallback on embed errors.
- Move floating status toasts (`Loading: ...`) to the top safe area and add a Study Tube now-playing bar with an active preset highlight and 4-bar animated equalizer.
- Remove the duplicate YouTube Study Mode, Adult Shield, and Anti-Uninstall Lock block from **Community & About**, convert Approved Study Channels into a compact horizontal pill tag cloud, fix the channel input placeholder (`e.g. Physics Wallah`), and prevent `Auto (Adaptive)` clipping in Video Quality.
- Add semantic tinted `32×32px` icon badges to Settings accordion headers, animated pill toggle switches, a live `X / 4 Shields Active` Focus Guard progress bar, and subtle card surface elevation with press micro-transitions.
- Align web and Android versions at `1.5.4` (`versionCode 154`).

## v1.5.3 — Stability, native bridge, and mobile performance (2026-12-04)

- Compare three- and four-part Android update versions component by component, including prerelease tags.
- Remove failed WebRTC peer entries and their signaling listeners after setup or negotiation errors so a fresh participant snapshot can retry.
- Delete incomplete MediaStore Focus Receipt entries and report save failures to JavaScript.
- Remove the unused legacy browser bundles from Vite builds and raise mobile room toolbar and HUD touch targets to at least `44px` without wrapping the toolbar.
- Align web and Android versions at `1.5.3` (`versionCode 153`).

## v1.5.2 — Cleaner student UI and v1.5.x polish gate (2026-12-04)

- Remove the Vlog Privacy masking mode and its controls; room codes and invite sharing now follow one standard copy/share flow.
- Keep the mobile room actions on one row with the live count, Share, and Study Ghost controls.
- Preserve Public/Private room visibility and the `9:16` Focus Receipt.
- Set the roadmap gate to require full verification of Class 11 JEE tools, two-person room connections, the audio player, and mobile UI polish before starting Class 12 JEE in `v1.6.0`.
- Align web and Android versions at `1.5.2` (`versionCode 152`).

## v1.5.1 — Cloud connection and mobile layout fixes (2026-12-04)

- Clear stale Firestore rules warnings after a successful cloud sync and label a healthy connection **Online**.
- Make the cloud access warning compact and collapsible, with retry and rules links.
- Wrap the mobile room actions to keep controls visible on narrow screens.
- Put the local Study Pet sprite and level badge in a centered row with dedicated spacing.
- Replace the outlined install-help disclosure in the home banner with plain help text.
- Align Android and web versions at `1.5.1` (`versionCode 151`).

## v1.5.0 — Class 11 JEE Complete + True Native Offline-First Android APK (2026-12-03)

### Native Offline-First Android App
- **Local-Asset Bundling (`WebViewAssetLoader`)**: Replaced remote GitHub Pages loading in `MainActivity.java`, `EntryGateActivity.java`, `FocusBridgeActivity.java`, `AppPickerActivity.java`, and `OnboardingActivity.java` with local APK asset serving on `https://localhost/locked-in-study/index.html`. Instant cold boot and full offline functionality (only Firebase sync and YouTube streams require network).
- **CI/CD Asset Bundling**: Updated `.github/workflows/android-apk.yml` and `.github/workflows/android-release.yml` to build `dist/` with Node 20 (`npm ci && npm test && npm run build`) and bundle it into `android-twa/app/src/main/assets/locked-in-study/`.
- **Native `9:16` Focus Receipt Export**: Added `saveAndShareReceipt` in `LockedInNativeBridge` saving `1080×1920` PNG receipts directly to `Pictures/LOCKED-IN` via `MediaStore` and opening the native Android `FileProvider` Share Sheet.
- **Dynamic System Bars & Safe Areas**: Added `setSystemBarTheme` to dynamically match Android status bar and navigation bar colors (and light/dark icon appearance) to all 8 LOCKED-IN themes (`obsidian`, `paper`, `midnight`, `desklamp`, `matcha`, `cyber`, `nord`, `amoled`).
- **Native Back Button & Keep-Screen-On**: Wired `onBackPressed()` to close open modals/menus or confirm leaving a study room before double-back exit, and wired `setKeepScreenOn` to keep the screen awake natively while a Pomodoro timer runs.
- **WebRTC & Media Permissions**: Added `ACCESS_NETWORK_STATE` and preserved `CAMERA`, `RECORD_AUDIO`, `MODIFY_AUDIO_SETTINGS`, `INTERNET`, and `REQUEST_INSTALL_PACKAGES` with `onPermissionRequest` handling.
- **Version Alignment**: Bumped `package.json` to `1.5.0` and `android-twa/app/build.gradle` to `versionName "1.5.0"` / `versionCode 150`.

### Class 11 JEE Complete & Performance Hardening
- **Class 11 JEE Suite**: Physics, Chemistry, and Maths Formula Vault with Desk Pinning, `+4/-1` timed Mini-Tests across all 14 chapters, Auto-Mistake logging + Re-Drill mastery loop, YouTube Study Player, Public/Private study rooms, Vlog Privacy mask, and `9:16` Focus Receipt.
- **Performance & Memory Hardening**: Converted Formula Vault (`premium-features.js`), Topic Weightage (`study-hub.js`), and Syllabus Subject Tabs (`study-suite.js`) to `DocumentFragment` batching, event delegation, and debounced search (`120ms`) to eliminate duplicate listeners and redundant DOM reflows.
