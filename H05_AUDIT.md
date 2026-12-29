# H-05 Sync Engines Audit & Consolidation Design Doc

> **Status**: Audit-only design doc (no code changes, no version bump, no tag).
> **Scope**: `AccountSyncManager`, `FirestoreSyncManager`, `ProgressSyncCoordinator` / `ProgressSyncRepository`, `SyncRepository` (+ `SyncSerializer` / `SyncConflictResolver`).
> **Verified against**: commit `c6aec622` (`v3.5.30`, `vc 377`), `firestore.rules` (887 lines), 143 screenshot goldens.

---

## Section 1: Current State of the 4 Engines

| Engine | Entry points | Writes to (paths) | Merge policy | Credential |
| :--- | :--- | :--- | :--- | :--- |
| **`AccountSyncManager`**<br>(`AccountSyncManager.kt`) | - `start(context, onApplied)` (`NativeMainActivity.kt:2728`, 45s poll loop)<br>- `stop()` (`NativeMainActivity.kt:2741`)<br>- `onSignedIn(context)` (`AccountMigrationManager.kt:269, 356`)<br>- `onSignedOut()` (`AccountMigrationManager.kt:82`)<br>- `requestSync(context)` (`StudyHistoryStore.kt:355`, 1.5s debounce)<br>- `syncNow(context)` (read-merge-write single-flight)<br>**Gated** by `shouldRunFallback(!firestoreActive \|\| consecutiveFailures >= 3)` at `AccountSyncManager.kt:151-154, 202, 218, 285`. | **Cloud**: Single Firestore REST doc `users/{uid}/sync/state` holding gzipped+base64 `AccountSyncSnapshot` (`schemaVersion = 2`).<br>**Local**: `lockedin_native_focus` (via `StudyHistoryStore`), `lockedin_account_sync_v1`, `EconomyAndPetStore.importBackupJson(...)`, Room lecture checkpoints (`writeCheckpointsToRoom`).<br>**Side effect**: M-13 chunked legacy session migration calls `FirestoreSyncManager.migrateLegacySessions(...)`. | **Pure `AccountSyncMerge`**:<br>- **Study**: additive union by `id`, later `timestampMs` wins on collision; `dailyMinutes` = `maxOf(local, remote)`; `resolvedMistakes` = set union.<br>- **Settings**: per-key `StampedValue` LWW by `updatedAtMs` (remote wins wholesale when `localPristine`).<br>- **Economy**: whole-blob LWW by `economy.updatedAtMs` (strips volatile `exportedAtMs`; remote wins wholesale when `localPristine`). Never merges coin totals.<br>- **Race guard**: skips local apply if `studySignature(context)` changed mid-flight. | REST ID token + UID from `PresenceAuth.getTokenAndUid(context)` + `WEB_API_KEY`. Checks `!isGuestMode` and non-blank signed-in email. |
| **`FirestoreSyncManager`**<br>(`FirestoreSyncManager.kt`) | - `onSignedIn(context)` (`AccountMigrationManager.kt:270, 357`)<br>- `onConnectivityRestored(context)` (`AutoSyncTrigger.kt:97`)<br>- `startMetaListener(context)` (real-time snapshot listener on `prefs/sync_meta`)<br>- `notifyLocalWrite(context, tag)` (debounced; direct callers + via `SyncRepository.notifyLocalWrite`)<br>- `syncNow(context, userInitiated)`<br>- `forceRedownloadFromCloud(context)`<br>- `clearSyncStateOnSignOut(context)` (via `SyncRepository`) | **Cloud**: 29 subcollections under `users/{uid}/{collection}/{docId}`:<br>`sessions`, `session_retros`, `cards`, `student_context`, `lecture_checkpoints`, `pyq_attempts`, `chapter_stats`, `chapter_aliases`, `syllabus_subjects`, `syllabus_chapters`, `syllabus_topics`, `formula_bank`, `mistakes`, `doubt_threads`, `doubt_messages`, `mock_tests`, `mock_results`, `definition_bank`, `focus_goal`, `session_templates`, `notebook_pages`, `bookmarks`, `lecture_recordings`, `peer_pods`, `pod_memberships`, `pod_checkins`, `body_checkins`, `decks` (auto-split `__pN` docs >800KB), `prefs` (`prefs/settings` + `prefs/sync_meta`).<br>**Local**: `lockedin_native_focus` (syncable prefs), Room via `SyncRoomBridge.applyAll(...)`, sync metadata SP. | **Dirty-aware server-timestamp LWW (`v3.5.25+`)**:<br>- `resolveRecordDirtyAware`: `localIsDirty = local.updatedAtMs > localLastSyncedServerMs` → `PUSH_LOCAL` (protects offline local edits). Otherwise uses `cloudServerMs > localLastSyncedServerMs` → `PULL_CLOUD`. Falls back to `resolveRecordWithServerCursor` / client `updatedAtMs`.<br>- `buildPullOnlyPayload` filters cloud payload so `SyncConflictResolver.merge` never overwrites `PUSH_LOCAL` dirty edits.<br>- **Streak**: `mergeStreakRecord` takes `maxOf` for `streakDays`, `currentStreak`, `longestStreak`, `streak_freezes_available`, `cleanDaysSinceLastFreeze`.<br>- **Writes**: batched (`MAX_BATCH_OPS`, 8 MiB cap) with `FieldValue.serverTimestamp()` in `updatedAtServer`. | Firebase Android SDK `FirebaseAuth.getInstance().currentUser?.uid` (checked against `!isGuestMode`). Firestore SDK with `PersistentCacheSettings`. |
| **`ProgressSyncCoordinator`** / **`ProgressSyncRepository`**<br>(`ProgressSyncRepository.kt`) | - `start(context)` (`NativeMainActivity.kt:309`, collects `EconomyAndPetStore.state` with debounce)<br>- `retryNow(context)` (`NativeMainActivity.kt:1974, 2723`, `ProfileSheet.kt:1172`)<br>- `setPaused(boolean)` (`AccountScreen.kt:152, 157, 176` during account deletion)<br>- `ProgressSyncRepository.deleteAllCloudData(...)` (`AccountMigrationManager.kt:538`, H-02 deletion) | **Cloud**: Single Firestore REST doc `users/{uid}/progress/state` (`PATCH` with `fields`).<br>**Local**: `EconomyAndPetStore.updateFromSync(...)`, `StudyHistoryStore.applyProgressSnapshot(ctx, streakDays, totalFocusMinutes, lastStudyDate)`. | **Strict client-timestamp LWW**:<br>- First sync for a `uid` does `GET`; restores cloud only if `cloud.updatedAtMs > local.updatedAtMs` (`shouldRestoreCloud`).<br>- Subsequent syncs `PATCH` when `sameProgressPayload(local, lastUploaded)` is false (ignores `updatedAtMs`).<br>- Upload stamp is `maxOf(now, local.updatedAtMs)`.<br>- Never merges coin totals or accessory sets; restores `coins`, `petXp`, themes, pets, accessories wholesale.<br>- `isAdminUnlimited` deliberately excluded. | REST ID token + UID from `PresenceAuth.getTokenAndUid(context)` (rejects guest/blank email). |
| **`SyncRepository`**<br>(`SyncRepository.kt`) | - **Facade object** (`SyncRepository.kt:419-486`): `uiState`, `prefs`, `isAutoSyncEnabled`, `setAutoSyncEnabled`, `getLastSyncAtMs`, `refreshUiState`, `notifyLocalWrite`, `onConnectivityRestored`, `clearSyncStateOnSignOut`, `syncNow`, `forceRedownloadFromCloud`.<br>- Shared pure helpers: `SyncSerializer` (schema/prefs filter), `SyncConflictResolver` (merge), `PendingSyncWrite` (queue). | **No independent cloud write path.** The Google Drive auto-sync writer was retired in Milestone O (`v3.2.3`); `SyncRepository` delegates 100% of active sync calls to `FirestoreSyncManager`.<br>Legacy names still present in `SyncSerializer`: `DRIVE_SYNC_FILE_NAME = "lockedin_sync.json"`, `DriveSyncUiState`, `DriveSyncStatusKind`, bucket `"focus_goals"` (mapped to `"focus_goal"` by `FirestoreSyncManager`), `"streak_state"`. | Delegates active sync to `FirestoreSyncManager`.<br>`SyncConflictResolver.merge` is LWW per record (`cloudRec.updatedAtMs >= existing.updatedAtMs`), `maxOf` for `streakDays` and `streak_freezes_available`. Used by `FirestoreSyncManager` with `buildPullOnlyPayload` (`v3.5.25+`). | Delegates entirely to `FirestoreSyncManager` (Firebase Auth SDK). |

---

## Section 2: Overlap Matrix

| Data path / domain | Engines writing it | Potential conflicts |
| :--- | :--- | :--- |
| **Economy** (`coins`, `petXp`, themes, pets, accessories) | `ProgressSyncCoordinator` (`users/{uid}/progress/state`)<br>`AccountSyncManager` (`users/{uid}/sync/state`, fallback only) | **2 engines.** Different doc paths, same local store (`EconomyAndPetStore`). If `AccountSyncManager` triggers fallback (after 3 Firestore failures), it can overwrite local economy via `importBackupJson` with an older/divergent blob from `sync/state`, then `ProgressSyncCoordinator` immediately re-uploads that stale state to `progress/state`. |
| **Streak** (`streakDays`, `longestStreak`, freezes, `lastStudyDate`) | `FirestoreSyncManager` (`prefs/settings` + `streak_state` bucket)<br>`ProgressSyncCoordinator` (`users/{uid}/progress/state`)<br>`AccountSyncManager` (`users/{uid}/sync/state`, fallback only) | **3 engines.** `FirestoreSyncManager` takes `maxOf` on `streakDays`/`streak_freezes_available`. `ProgressSyncCoordinator` does blind LWW (`applyProgressSnapshot`) and can regress `streakDays` or `totalFocusMinutes` if `progress/state` has a newer `updatedAt` than local. `AccountSyncManager` recomputes `streakDays` from `dailyMinutes` on apply. |
| **Prefs / Settings** (`lockedin_native_focus`, `StudyHistoryStore.PREFS_NAME`) | `FirestoreSyncManager` (`prefs/settings`)<br>`AccountSyncManager` (`sync/state`, fallback only) | **2 engines.** Different key filters: `FirestoreSyncManager` uses `SyncSerializer.isPrefKeySyncable` (excludes `theme`, `locale`, `haptics`, `sound_effects`, `ai_key_*`), while `AccountSyncManager.buildLocalSnapshot` iterates **all** keys in `StudyHistoryStore.PREFS_NAME` and `lockedin_native_focus` (excluding only `STUDY_OWNED_KEYS` and `DEVICE_LOCAL_KEYS`). In fallback mode, `AccountSyncManager` can sync keys `FirestoreSyncManager` deliberately excluded. |
| **Sessions & Study History** (`sessions`, `dailyMinutes`, `powerBreaks`, `resolvedMistakes`, `lecture_checkpoints`) | `FirestoreSyncManager` (`sessions`, `lecture_checkpoints`, etc. via `SyncRoomBridge`)<br>`AccountSyncManager` (`sync/state`, fallback only, direct SP + Room writes) | **2 engines.** `FirestoreSyncManager` uses per-record dirty-aware server-timestamp LWW in Room. `AccountSyncManager` uses union-by-id + `maxOf(dailyMinutes)` in legacy SP blobs (`StudyHistoryStore`). Note: `AccountSyncManager` is explicitly quarantined in its own docstring as Sprint 1 SP reader while Room is app source of truth. |
| **Total Focus Minutes** | `ProgressSyncCoordinator` (`progress/state.totalFocusMinutes`)<br>`FirestoreSyncManager` (derived from `sessions` / Room)<br>`AccountSyncManager` (derived from `dailyMinutes` SP blob) | **3 engines.** `ProgressSyncCoordinator` writes/restores a flat scalar `totalFocusMinutes` independently of the underlying `sessions` records. Restoring a newer `progress/state` can mismatch actual session sums. |
| **`focus_goals` / `focus_goal`** | `FirestoreSyncManager` only (`users/{uid}/focus_goal`) | **1 engine.** Bucket name `"focus_goals"` in `SyncSerializer` is only an in-memory alias mapped to `COLLECTION_FOCUS_GOAL = "focus_goal"` in `FirestoreSyncManager`. No actual multi-engine conflict. |

> **HALT-check note on unexpected paths**: Economy is written to **2** cloud paths (`progress/state` and fallback `sync/state`), NOT 3 — `FirestoreSyncManager` does **not** touch economy at all. **Streak** and **Total Focus Minutes** are written/restored by **3** engines. `AccountSyncManager` also lacks `SyncSerializer.isPrefKeySyncable` filtering, creating an unexpected secret/device-local leak surface if fallback ever fires (e.g., keys in `lockedin_native_focus` other than `STUDY_OWNED_KEYS` / `DEVICE_LOCAL_KEYS`).

---

## Section 3: Merge Policy Conflicts

1. **Economy (`ProgressSyncCoordinator` vs `AccountSyncManager`)**
   - `ProgressSyncCoordinator`: strict client `updatedAtMs` LWW (`cloud.updatedAtMs > local.updatedAtMs`). No coin merging.
   - `AccountSyncManager`: whole-blob `economy.updatedAtMs` LWW (`remote > local`, strips `exportedAtMs`), or remote-wins if `localPristine`.
   - **Who wins**: Whichever runs last against `EconomyAndPetStore`. Because `AccountSyncManager` calls `importBackupJson`, it triggers a `StateFlow` emission that `ProgressSyncCoordinator` observes and uploads to `progress/state`.
   - **Data-loss scenario**: Device A earns coins while Firestore is temporarily failing 3x (triggering `AccountSyncManager` fallback). `AccountSyncManager` pulls an older `sync/state` blob (if remote clock is ahead or local `economy_stamp_ms` is stale), overwrites `EconomyAndPetStore`, and `ProgressSyncCoordinator` persists the regressed coin balance to `progress/state`.

2. **Streak & Total Focus Minutes (`FirestoreSyncManager` vs `ProgressSyncCoordinator` vs `AccountSyncManager`)**
   - `FirestoreSyncManager`: `maxOf` invariant (`mergeStreakRecord` + `SyncConflictResolver.merge`).
   - `ProgressSyncCoordinator`: blind LWW via `StudyHistoryStore.applyProgressSnapshot`.
   - `AccountSyncManager`: recomputes `streakDays` from `maxOf(dailyMinutes)`.
   - **Who wins**: Last writer to `StudyHistoryStore`.
   - **Data-loss scenario**: User spends coins on Device B (bumping `EconomyState.updatedAtMs` while `streakDays` is stale on Device B). On Device A's next resume/sign-in, `ProgressSyncCoordinator` sees `cloud.updatedAtMs > local.updatedAtMs` and calls `applyProgressSnapshot` with Device B's lower `streakDays` / `totalFocusMinutes`, regressing Device A's earned streak until the next `FirestoreSyncManager` pull.

3. **Prefs / Settings (`FirestoreSyncManager` vs `AccountSyncManager`)**
   - `FirestoreSyncManager`: `SyncSerializer.isPrefKeySyncable` allowlist + dirty-aware server cursor (`v3.5.25+`).
   - `AccountSyncManager`: blocklist (`STUDY_OWNED_KEYS`, `DEVICE_LOCAL_KEYS`) + per-key client `updatedAtMs` LWW.
   - **Who wins**: Last writer to `SharedPreferences`.
   - **Data-loss scenario**: Cross-device clock skew in fallback mode lets an older device overwrite newer prefs; more importantly, keys excluded by `SyncSerializer.isPrefKeySyncable` (such as `ai_key_*` or `ai_provider_selected`, if ever placed in `lockedin_native_focus`) are NOT excluded by `AccountSyncManager`'s blocklist.

4. **Study History / Sessions (`FirestoreSyncManager` vs `AccountSyncManager`)**
   - `FirestoreSyncManager`: Room-backed, per-record `resolveRecordDirtyAware` using server timestamps (`updatedAtServer`).
   - `AccountSyncManager`: SP-backed, additive union by `id` + later client `timestampMs`.
   - **Who wins**: Room is app source of truth; `AccountSyncManager` only writes legacy SP blobs (except `lecture_checkpoints`, which it writes directly to Room).
   - **Data-loss scenario**: Offline edits on Room records are protected by `resolveRecordDirtyAware`, whereas `AccountSyncManager` writes raw SP blobs that `FirestoreSyncManager` no longer treats as authoritative. Divergent checkpoint writes in fallback mode bypass `updatedAtServer` tracking.

---

## Section 4: Active vs Dormant

| Engine | Runs on signed-in flow today? | Status after `v3.5.20–v3.5.30` | Orphaned / deletable? |
| :--- | :--- | :--- | :--- |
| **`FirestoreSyncManager`** | **YES** (primary) | Actively maintained (`v3.5.25+` dirty-aware LWW, `updatedAtServer`, `buildPullOnlyPayload`, H-02/H-06). | **Primary SoT — KEEP.** |
| **`ProgressSyncCoordinator`** | **YES** (always active) | Still started unconditionally in `NativeMainActivity.kt:309`; sole active cloud path for economy (`coins`, `petXp`, themes, pets, accessories). | **ACTIVE — KEEP until economy folds into `FirestoreSyncManager`.** |
| **`AccountSyncManager`** | **DORMANT normally** (3-failure fallback only) | Gated behind `shouldRunFallback(!firestoreActive \|\| consecutiveFailures >= 3)`. Still owns M-13 chunked legacy session migration (`extractLegacyStudyRecords`) and fallback UI status flow in `SettingsHub.kt:1502`. | **Partially superseded.** Cannot delete outright until M-13 migration is extracted/completed and `SettingsHub` status observer moves to `FirestoreSyncManager`. |
| **`SyncRepository`** | **YES (as facade only)** | Old Drive auto-sync writer is **already dead/retired** (`v3.2.3`). Object is purely a delegating facade over `FirestoreSyncManager`, plus shared pure helpers (`SyncSerializer`, `SyncConflictResolver`, `PendingSyncWrite`). | **Facade is harmless; legacy Drive naming is debt.** Do not delete `SyncSerializer`/`SyncConflictResolver`; rename/clean up Drive-era names later. |

**Bottom line on "2+ dormant" halt check**: Only **1** full engine (`AccountSyncManager`) is dormant on normal signed-in flow (3-failure fallback); `SyncRepository`'s *old Drive writer* is already retired, leaving a thin facade. Both `FirestoreSyncManager` and `ProgressSyncCoordinator` actively fire on every signed-in session.

---

## Section 5: Recommended Consolidation Plan (5 Steps — Zero Cloud Functions Required)

Target architecture: **`FirestoreSyncManager` is the single signed-in source of truth.** Economy moves into a single Firestore collection (`users/{uid}/economy/state`, or `prefs/economy`) inside `FirestoreSyncManager` using server timestamps + dirty-aware LWW. All steps are **100% client-side / Spark-safe** (zero Cloud Functions / Blaze dependency).

| Step | Scope (1 patch) | Files & functions | Risk & data loss | Tests needed | Effort | Cloud Functions / Blaze? | Rollback |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Step 1** | **Stop streak/focus-minute regression in `ProgressSyncCoordinator`** | `ProgressSyncRepository.kt`: stop calling `StudyHistoryStore.applyProgressSnapshot(...)` when `FirestoreSyncManager.isFirestoreActiveForDedupe(ctx)` is true (keep `streakDays`/`totalFocusMinutes` read-only mirrors in `progress/state` for backward compat). | **Low.** Stops clobbering `maxOf` streak with blind LWW; economy untouched. | JVM unit test verifying `applyProgressSnapshot` skipped when Firestore sync active, still runs when inactive. | **S** | **No** | Flip guard condition off / revert single commit. |
| **Step 2** | **Add `SyncSerializer.isPrefKeySyncable` filter to `AccountSyncManager`** | `AccountSyncManager.kt` (`buildLocalSnapshot`): reject non-syncable keys using `SyncSerializer.isPrefKeySyncable(key)` as defense-in-depth while fallback still exists. | **Low.** Prevents secret/device-local prefs leaking if 3-failure fallback triggers. | Unit test in `AccountSyncManagerStateTest` verifying `ai_key_*` / `theme` / `haptics` never enter snapshot. | **S** | **No** | Revert single filter check. |
| **Step 3** | **Fold Economy into `FirestoreSyncManager` (dual-write shadow phase)** | `FirestoreSyncManager.kt` (add `economy` collection or `prefs/economy` doc using `resolveRecordDirtyAware` + `updatedAtServer`); `ProgressSyncCoordinator` keeps writing `progress/state` during shadow window. | **Medium.** Must keep `isAdminUnlimited` local-only and never merge coin totals. | Unit test for economy round-trip, dirty-aware LWW, `isAdminUnlimited` exclusion, and `userSubcollectionsForDeletion()` inclusion (H-02). | **M** | **No** | Disable `economy` sync flag in `FirestoreSyncManager`; `ProgressSyncCoordinator` remains live. |
| **Step 4** | **Promote `FirestoreSyncManager` economy as primary; pause `ProgressSyncCoordinator` when active** | `ProgressSyncRepository.kt` (`ProgressSyncCoordinator`): pause uploads/restores when `FirestoreSyncManager.isFirestoreActiveForDedupe(ctx)` is true (keep `ProgressSyncRepository.deleteAllCloudData` for H-02). Add one-time importer from `users/{uid}/progress/state` when `users/{uid}/economy/state` is missing. | **Medium.** Existing users must not lose coins/unlocks if `economy/state` doesn't exist yet; importer handles first read cleanly. | JVM unit tests: (a) fresh install adopts `economy/state`, (b) upgrade user with only `progress/state` migrates once, (c) `deleteAllCloudData` still wipes both. | **M** | **No** | Re-enable `ProgressSyncCoordinator` unconditionally. |
| **Step 5** | **Demote `AccountSyncManager` to M-13-only one-time importer; remove 3-failure fallback write path** | `AccountSyncManager.kt`, `NativeMainActivity.kt:2728`, `StudyHistoryStore.kt:355`, `SettingsHub.kt:1502`. Keep `extractLegacyStudyRecords` + `nextMigrationChunk` for users with `schemaVersion < 2` in `sync/state`; move `SettingsHub` status observer to `FirestoreSyncManager.uiState`; remove 45s poll loop and `requestSync` fallback writes. (Keep `SyncRepository` pure helpers; optionally rename `DRIVE_*` labels in a later cosmetic cleanup.) | **Low–Medium.** Only affects legacy `sync/state` fallback path (already dormant normally). Verify M-13 users still drain their chunks before deleting `sync/state`. | Unit tests for M-13 one-time import path + verify `SettingsHub` displays `FirestoreSyncManager.uiState`. | **M** | **No** | Re-enable `shouldRunFallback` gate and 45s loop. |

> **Scope check**: **5 steps total** (under the 6-step halt threshold). **Zero steps require Cloud Functions or Blaze.**

---

## Section 6: Migration Path for Existing Users

Existing accounts may hold data in **all three** locations simultaneously:
1. `users/{uid}/sync/state` (legacy `AccountSyncSnapshot`, gzipped+base64, `schemaVersion = 1` or `2`)
2. `users/{uid}/progress/state` (active `ProgressData` scalar doc)
3. `users/{uid}/{29 collections}` (active `FirestoreSyncManager` docs)

### Strategy: Dual-Write Window + Lazy One-Time Client Import (No Destructive Big-Bang)
- **Step 3** ships a dual-write window: `FirestoreSyncManager` writes `users/{uid}/economy/state` alongside `ProgressSyncCoordinator` writing `users/{uid}/progress/state`.
- **Step 4** activates read precedence on sign-in / first sync:
  1. If `users/{uid}/economy/state` exists → authoritative (dirty-aware `updatedAtServer` LWW).
  2. Else if `users/{uid}/progress/state` exists → **one-time import** into `EconomyAndPetStore`, write to `economy/state`, mark `economy_migrated_v1 = true` locally.
  3. Else if `users/{uid}/sync/state` exists (very old account) → one-time import of `snapshot.economy.backupJson` (never overwriting newer local data).
- **Study sessions**: M-13 chunked migration (`200` records/chunk via `migrateLegacySessions`) already handles `sync/state` `schemaVersion < 2` → `sessions` collection. Keep it until telemetry shows `legacy_sessions_pending == 0`.
- **Do NOT delete `users/{uid}/progress/state` or `users/{uid}/sync/state` automatically** during consolidation; only account deletion (`deleteAllCloudData`, H-02) removes them.

### Verification (No Data Loss)
- Add unit tests covering: (a) `progress/state`-only account upgrades without losing coins/themes/pets/accessories, (b) `economy/state` + `progress/state` conflict resolves cleanly without doubling/zeroing coins, (c) `isAdminUnlimited` is never granted or revoked by migration.
- Device test on iQOO 15 / Vivo Y33s: sign in with an existing account, verify coin total, unlocked themes/pets, streak, and recent sessions match pre-upgrade values.

### Rollback
- Because `progress/state` and `sync/state` remain untouched in Firestore during Steps 1–5, rolling back any APK step restores full read/write capability against the prior doc immediately.

### Fresh Install vs Upgraded Install
- **Fresh install**: No local progress (`updatedAtMs == 0L`). Pulls `economy/state` (or falls back once to `progress/state` if older account) + 29 collections from `FirestoreSyncManager`. Never pushes empty local defaults over cloud.
- **Upgraded install**: Keeps local `EconomyAndPetStore` + Room DB untouched. Step 3 seeds `economy/state` from local state if missing; Step 4 uses dirty-aware LWW thereafter.

---

## Section 7: Ship Sequence Recommendation

Staged rollout is strongly recommended (do **not** bundle Steps 1–5 into one patch):

1. **Patch 5g** — **Step 1 + Step 2** (both `S`, zero migration risk). Stops streak regression and closes `AccountSyncManager` prefs filter gap. *Good bundle candidate*: **Batch 3 page pill** (low-risk UI polish).
2. **Patch 5h** — **Step 3** (`M`, dual-write economy shadow phase in `FirestoreSyncManager`). Zero behavior regression risk since `ProgressSyncCoordinator` remains live. *Good bundle candidate*: **Batch 5 shape morph / review chip** (pure presentation).
3. **Patch 5i** — **Step 4** (`M`, promote `economy/state` + lazy one-time importer from `progress/state`; pause `ProgressSyncCoordinator` when Firestore sync active). Ship **alone** (no unrelated UI churn) so any migration issue is isolated.
4. **Patch 5j** — **Step 5** (`M`, demote `AccountSyncManager` to M-13-only importer, move `SettingsHub` observer to `FirestoreSyncManager.uiState`, remove 45s poll loop). *Good bundle candidate*: **Batch 7 smart fade** (small polish).
5. **Cloud Functions / Blaze note**: None of Steps 1–5 require Cloud Functions or Blaze. Only the **already-known H-02 orphaned collections** (`feedback`, `friend_requests`, `wall_of_shame` in `ProgressSyncRepository.kt:241-245`) remain Blaze-blocked for server-side owner deletion.

---

## G2 — L-08 Feasibility (Jest + `@firebase/rules-unit-testing`)

**Verdict: FEASIBLE (Yes) — recommend DEFER until after H-05 Steps 1–4 or run as a dedicated CI-only PR.**

- **Repo facts**:
  - `firestore.rules` is **887 lines**, deployed via `.github/workflows/firestore-rules.yml` on `ubuntu-latest` with **Node 20** (already configured).
  - `package.json` currently uses Node built-in test runner (`node --test tests/*.test.mjs`, ESM) with **no** Jest or `@firebase/rules-unit-testing` installed yet.
- **CI runner blockers**:
  - Firebase Firestore Emulator requires **Java 11+** on the runner (`ubuntu-latest` includes Java 17 by default; Termux local runs would need extra setup, so run L-08 in **GitHub Actions**, not on-device Termux).
  - Adds ~30–60s emulator download/startup per CI run (mitigate with `actions/cache` on `~/.cache/firebase/emulators`).
  - Prefer `node --test` + `@firebase/rules-unit-testing` (or isolated `tests/rules/package.json`) so root ESM `package.json` doesn't need a Jest migration.
- **Effort**: **M** (~1–2h CI workflow + emulator config + core rule matrix tests covering `users/{uid}/*`, `progress/state`, `economy/state`, H-02 delete rules, and `feedback`/`friend_requests`).
- **Recommendation**: **Implement right after Patch 5h/5i** (once `economy/state` rule is added to `firestore.rules`), or in a standalone CI-only patch so it never blocks app releases.
