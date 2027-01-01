# LOCKED-IN Study — Whole-App Brutal Audit (v3.5.17, versionCode 364, HEAD 8c4c2451)

Read-only audit of `app.omkar.lockedin` (landing page, native Jetpack Compose app, Firestore rules, CI). Only this file was overwritten. `firestore.rules` in the repo is untouched; the optimized rules below are proposed for review/deploy.

- Scope: 430 Java/Kotlin source files, 356 test files, `AndroidManifest.xml`, `build.gradle`, `proguard-rules.pro`, 933-line `firestore.rules`, `functions/index.js`, workflows.
- Format: per-finding template in Parts B–F. Every rule change cites its Kotlin/Java call site. Tightenings that would break an in-use feature are quarantined under **DO-NOT-SHIP**, never silently applied.
- `session_retros` PERMISSION_DENIED is treated as a likely stale production deploy, not a repo rule bug: `'session_retros'` is in the allowlist (`firestore.rules:630`) and `MicroRetro.kt` writes `users/{uid}/session_retros/{sessionId}` (`MicroRetro.kt:27,50`). Confidence: high.

---

## Top 10 ROI (highest value per unit change)

| ROI | Finding | Why first | Effort |
|---|---|---|---|
| R1 | H-01 | Add missing `feedback` rule (call site `WeeklyReviewRepository.kt:59-70,112-113`); weekly review currently fails silently on every device | S |
| R2 | H-03 | Add member timer-only update branch to `rooms/{roomId}` update rule; unblocks non-host timer sync + avoids whiteboard fast-path fallback | S |
| R3 | H-04 | Wipe `ByokVault` on sign-out (`AccountMigrationManager.kt:81-94` only clears `AiKeyStore`) | S |
| R4 | B-01 | Lock down exported `FocusBridgeActivity` + remove secret overwrite from `lockedin://focus` deep links | S |
| R5 | H-02 | Complete account deletion (Cloud Function recursive wipe of all 29 synced collections + social/room docs); current deletion orphans nearly all user data | M |
| R6 | M-01 | Fix `WeeklyReviewRepository.flushQueue` to require server acknowledgement + failure listener; local-cache `onSuccess` drops queued feedback | S |
| R7 | M-11 | Make `firestore-rules.yml` fail loudly when credentials are missing; add emulator rules tests | S |
| R8 | M-12 | Normalize/cancel in-flight stroke on canvas resize/rotation; commit uses new size today | S |
| R9 | M-07 | Add `dataExtractionRules`/`fullBackupContent` excluding encrypted prefs, legacy plaintext BYOK/presence prefs, crash logs | S |
| R10 | M-08 | Preload BYOK config off main thread; `ByokVault.getConfig` constructs EncryptedSharedPreferences + MasterKey inside composables | S |

## Top 10 Risk (ranked by exploitability × impact)

| Risk | Finding | Threat |
|---|---|---|
| 1 | B-01 | Any installed app/browser link can stop/start focus, rewrite allowlist, overwrite `PresenceAuth` API key and inject presence room/peer via exported `FocusBridgeActivity` |
| 2 | H-02 | Account deletion leaves all synced study data, social/room docs and profile data in Firestore forever (parent doc delete does not cascade) |
| 3 | H-04 | BYOK API keys remain on device after sign-out and are reused by the next account/guest |
| 4 | M-02 | Any authenticated user can read any user doc (stats, invite code, referral graph) and query the `users` collection |
| 5 | M-03 | Any authenticated user can list private rooms, `memberUids`, and participant rosters; private filter is client-side only |
| 6 | M-05 | Self-reported leaderboard entries writable directly by owner (client fallback path) |
| 7 | M-04 | Any authenticated user can write/read `rooms/{roomId}/events` for any room; payload is an arbitrary map |
| 8 | H-06 | Client-clock `updatedAtMs` delta cursors silently drop remote writes under clock skew |
| 9 | M-06 | `doubts` update lets any authenticated user claim `solverUid` on any doubt (no native writer; verify legacy before tightening) |
| 10 | M-11 | CI silently exits 0 when Firebase secrets are missing, leaving production rules stale (consistent with `session_retros` denial) |

---

## Optimized `firestore.rules` (proposed, not applied)

**5-line change summary**
1. Add `isValidFeedback(data)` helper matching `WeeklyReviewRepository.kt:59-70` exactly (fields `uid, rating, comment, createdAtMs, appVersion, platform, createdAt`).
2. Add `match /feedback/{docId}`: own-uid create only, admin read, `update/delete: if false` (no native reader exists).
3. Replace `rooms/{roomId}` update rule (`firestore.rules:655-658`) to add a timer-only branch for fresh room members.
4. Keep host/admin full-update path and all immutable-field checks unchanged.
5. No other rules modified; all `RulesSecurityTest.kt` invariants (balanced braces, `rules_version='2'`, helper names, preserved sync collection list, no rooms public read, no `exam_demand` change) remain satisfied.

### Change 1 — insert helper immediately before `function isValidSyncSnapshot(data)` (`firestore.rules:561`)

```javascript
    function isValidFeedback(data) {
      let allowedFields = [
        'uid', 'rating', 'comment', 'createdAtMs',
        'appVersion', 'platform', 'createdAt'
      ];
      return data.keys().hasOnly(allowedFields) &&
        data.uid is string && data.uid == request.auth.uid &&
        data.rating is number && data.rating >= 1 && data.rating <= 5 &&
        (!('comment' in data) || (data.comment is string && data.comment.size() <= 300)) &&
        data.createdAtMs is number && data.createdAtMs > 0 &&
        (!('appVersion' in data) || (data.appVersion is string && data.appVersion.size() <= 40)) &&
        (!('platform' in data) || (data.platform is string && data.platform.size() <= 20)) &&
        data.createdAt is timestamp;
    }
```

### Change 2 — insert after the closing brace of `match /exam_demand/{examId}` (`firestore.rules:931`) before the final two closing braces

```javascript
    match /feedback/{docId} {
      allow read: if isAdmin();
      allow create: if isAuthenticated() && isValidFeedback(request.resource.data);
      allow update, delete: if false;
    }
```

Call site proof: `WeeklyReviewRepository.kt:59-70` writes `uid` (current Firebase uid), `rating` (1..5), `comment` (sanitized to `WeeklyReviewLogic.MAX_COMMENT_CHARS = 300`, `WeeklyReviewLogic.kt:24,52-53`), `createdAtMs`, `appVersion`, `platform = "android"`, and `createdAt = FieldValue.serverTimestamp()`; `WeeklyReviewRepository.kt:112-113` and `:135-136` call `db.collection("feedback").add(...)`. No other client reads `feedback`.

### Change 3 — replace the `rooms/{roomId}` `allow update` block (`firestore.rules:655-658`) with

```javascript
      allow update: if isAuthenticated() &&
        isValidRoom(request.resource.data) &&
        areImmutableFieldsUnchanged(['createdAt', 'hostUid', 'hostId']) &&
        (
          isRoomHost(resource.data) ||
          isAdmin() ||
          (
            isRoomMember(roomId) &&
            request.resource.data.diff(resource.data).affectedKeys().hasOnly(['timerState', 'updatedAt'])
          )
        );
```

Call site proof: `RoomsViewModel.kt:1235-1255` calls `repository.updateRoomTimer(...)` for every participant (not only host); `FirebaseRoomsRepository.kt:1193-1236` PATCHes exactly `timerState` and `updatedAt` on `rooms/{roomId}` with the user token; `FirebaseRoomsRepository.kt:1342-1354` writes a fresh `members/{uid}` record with `updatedAt` on join/heartbeat, which is what `isRoomMember(roomId)` checks (`firestore.rules:355-357`). Host/admin path and all immutability checks are preserved.

**Not changed on purpose (see DO-NOT-SHIP):** `users/{userId}` read, `rooms/{roomId}` read, `leaderboard` entries write, `rooms/events` create/read, `doubts.solverUid`, `exam_demand` increment. Each fails a call-site or legacy-consumer check; changing any of them silently would lock out a shipped flow.

---

## DO-NOT-SHIP rules (tightenings that would lock out in-use features)

1. **DNS-01 — Do NOT tighten `users/{userId}` read (`firestore.rules:575`) to owner/admin only** while `ReferralRepository.findUidByInviteCode` runs a collection `runQuery` on `users` filtered by `inviteCode` (`ReferralRepository.kt:185-210`). Move invite resolution to a callable Cloud Function first.
2. **DNS-02 — Do NOT restrict `rooms/{roomId}` read (`firestore.rules:646`) to public/member-only** while the client fetches the room list and filters private rooms client-side (`FirebaseRoomsRepository.kt:223-226,406`) and `joinRoomByCode` reads the room doc before membership exists (`FirebaseRoomsRepository.kt:663-740`).
3. **DNS-03 — Do NOT change `leaderboard/{entryType}/entries/{userId}` writes (`firestore.rules:842-844`) to admin-only** while `LeaderboardRepository.pushEntryDirect` is the active fallback (`LeaderboardRepository.kt:112-147,300-316`); entries would be dropped whenever the callable fails. Remove/retry the fallback first.
4. **DNS-04 — Do NOT add any rule that forces `memberUids`-only fast membership for whiteboard/rooms, and do NOT remove the host branch** in the room update rule; joiners still attempt `updateRoomMemberUids` (`FirebaseRoomsRepository.kt:1356-1363`) and `isRoomMemberFast` deliberately falls back to fresh member records (`firestore.rules:359-365`). H-03 adds a narrow timer-only member branch; keep the host path intact.
5. **DNS-05 — Do NOT remove or rename any collection in the `users/{userId}/{collection}/{docId}` allowlist (`firestore.rules:626-639`)**. It matches `FirestoreDocCodec.COLLECTIONS` 1:1 (`FirestoreSyncManager.kt:43-73`); removing one causes silent per-collection sync failures on next delta pull.

Additional guardrails: do not gate `users/{uid}/sync/state` on stricter payload rules without updating `AccountSyncManager.kt:618-626,638-648` (gzip base64 up to 900k chars, schema string); do not deploy H-03 before verifying `isRoomMember` freshness on the join screen; do not restrict `rooms/events` write to members while `reportPeerOrPod` can run after the 2-minute member heartbeat expires (`FirebaseRoomsRepository.kt:641-661`, `firestore.rules:344-353`).

---

## LANDMINES

- **Two timestamps, two truths**: Firestore sync ordering/conflict/delta all trust client wall-clock `updatedAtMs` (`FirestoreSyncManager.kt:237,400-401,418,974,988`). Never rely on it for correctness until a server/revision ordering is introduced (H-06).
- **Deletion is not recursive**: deleting `users/{uid}` never removes subcollections. Any future cleanup code that only deletes the parent doc repeats H-02.
- **Rules deploy is best-effort in CI**: both `firestore-rules.yml:25-39` and `android-release.yml:170-183` print "Skipping..." and exit 0 without credentials; production rules can lag HEAD indefinitely (M-11). `session_retros` denial fits this.
- **Private rooms are only cosmetically private**: `visiblePublicRooms` filters after download (`FirebaseRoomsRepository.kt:223-226`); rules expose all room docs and participants to any auth user (M-03). Passcode fields remain allowed in `isValidRoom` (`firestore.rules:228,257-258`) even though native client never writes them (`legacy/js/webrtc-room.js` did).
- **Admin identity is defined twice**: rules hardcode `omkarpatel082010@gmail.com` (`firestore.rules:14-18`); app uses env/build-config `ADMIN_EMAIL` (`build.gradle:61,69`, `EconomyAndPetStore.kt:581-583`). If the CI secret is absent, admin UI and rules disagree.
- **Four sync writers exist**: FirestoreSyncManager subcollections, AccountSyncManager `/sync/state`, ProgressSyncCoordinator `/progress/state`, legacy `SyncRepository` Drive-named payload. Every new write path must pick one (H-05).
- **`feedback` fails open locally**: Firestore local cache resolves `add()` before server rejection, so `addOnSuccessListener` removes queue entries even when the server later denies (M-01). Do not trust client-side "submitted" toasts.
- **`session_retros` is allowlisted** (`firestore.rules:630`) and written by `MicroRetro.kt`; a PERMISSION_DENIED there is deployment drift, not a missing rule. Do not add duplicate rules for it.
- **App Check is client-installed only** (`AppCheckInitializer.java:23-28`); nothing in the repo proves console enforcement or API-key restrictions for the committed `android-twa/app/google-services.json`.
- **`rooms` timer vs `memberUids` writes are both denied for non-hosts today**; fixing timer via H-03 does not fix `updateRoomMemberUids` failures on join/leave (silent null return).

---

## Device-test debt (must run on iQOO 15 and Vivo Y33s; unit tests miss these)

| Test | Devices | Why |
|---|---|---|
| Pan/zoom/erase a dense notebook page (200+ strokes) and watch frame timing + memory | Y33s (primary), iQOO 15 | M-09 full-screen `ImageBitmap` rebake every 32px pan bucket and on every erase hit |
| Draw one long continuous stroke (5000+ samples), then highlighter stroke | Y33s | M-10 O(n²) wet outline rebuild per sample; per-frame `PathEffect` allocation |
| Rotate and enter split-screen mid-stroke | both | M-12 pixel-space `activePoints` committed against new `canvasSize` |
| Open AI Copilot/Doubt/Lesson screens first time after cold start, measure jank | Y33s | M-08 synchronous EncryptedSharedPreferences/MasterKey in composition |
| Cross-device sync with one device clock set +10 min / -10 min | both | H-06 delta cursor drops or mis-merges records |
| Non-host toggles room timer, second device joins later | both | H-03 rules fix + WebRTC vs Firestore timer consistency |
| Send `lockedin://focus/stop`, `/allowlist?packages=...`, `/presence-start?...` from adb/another app | both | B-01 exploit confirmation + fix verification |
| Sign in, save BYOK key, sign out, sign in as second account | both | H-04 key wipe; verify AI calls fail without new key |
| Delete account, then query Firestore REST as same uid (token still warm) and from admin SDK | server + device | H-02 orphaned subcollections |
| Force `EncryptedSharedPreferences` failure / backup-restore app data | Y33s | M-07 backup exclusion; legacy plaintext prefs (`lockedin_byok_fallback_vault`, `lockedin_presence_prefs`) |
| Physical back/gesture nav through deep link, widget, QS tile, share sheet | both | Only unit/Robolectric coverage; no instrumentation suite in repo |
| Low-memory/process-death during notebook edit + sync | both | Mid-stroke, queue, and Auth/Keystore restore behavior |

---

## Part B — Security & Access Control

### B-01 — Exported `FocusBridgeActivity` lets any app control focus blocking, allowlist, and PresenceAuth credentials
- **Severity:** Blocker
- **Category:** Security / exported components / deep links
- **Locations:** `android-twa/app/src/main/AndroidManifest.xml:172-184`; `android-twa/app/src/main/java/app/omkar/lockedin/FocusBridgeActivity.java:28-104`
- **Evidence:** Activity is `exported="true"` with custom VIEW/BROWSABLE scheme `lockedin://focus`; `handleUri` performs no caller/origin check. `/start` (`:32-58`) starts a focus session from any app; `/stop` (`:53-58`) stops it; `/presence-start` (`:59-79`) calls `PresenceAuth.configure(this, uri.getQueryParameter("key"))` (`:60`) — permanently overwriting the stored Firebase API key — and sets arbitrary room/peer/name; `/allowlist` (`:80-84`) overwrites the blocked-app allowlist; `/pick-apps`, `/permissions`, `/onboarding` launch internal activities.
- **Impact:** Any installed app or browser link can bypass focus blocking (add the blocked app to allowlist or stop the session), falsify presence, and poison the stored API key (breaking Firebase auth/sync for legitimate code). Also a Play/sideload attack surface.
- **Fix:** Set `exported="false"` if the retired TWA bridge is no longer used; otherwise protect with a signature-level permission and explicit caller checks, reject `/presence-start` query `key`/`peer`/`room` overrides (read from internal prefs only), and validate allowlist package names. Check `FocusMonitorService` action start permissions too.
- **Verification:** From adb/another app send each `lockedin://focus/*` URI; confirm rejection after fix. Unit-test URI parser rejects untrusted origins.
- **Effort:** S

### H-01 — `feedback` collection has no rule; all weekly review submissions are denied and silently queued forever
- **Severity:** High
- **Category:** Security rules / broken feature
- **Locations:** `firestore.rules:570-572` (catch-all deny), no `match /feedback` anywhere; `WeeklyReviewRepository.kt:59-70,112-113,135-137`; `WeeklyReviewLogic.kt:24,52-70`
- **Evidence:** `submit` and `flushQueue` call `db.collection("feedback").add(feedbackDocData(...))`. Rules contain no `feedback` match, so Firestore falls through to `match /{document=**} { allow read, write: if false; }`. `markSubmitted` runs before the write (`WeeklyReviewRepository.kt:81`), so the UI reports submission while the write is denied. Queue grows and is flushed on every cold start (`NativeMainActivity.kt:2724`) and resume (`NativeMainActivity.kt:505`).
- **Impact:** Zero weekly feedback ever reaches the backend; unbounded SharedPreferences queue; user trust/telemetry loss. `RulesSecurityTest` cannot catch it because it only checks substrings.
- **Fix:** Apply Change 1 + Change 2 in optimized rules block. Add emulator/unit test asserting client payload validates against `isValidFeedback`.
- **Verification:** Firebase rules emulator test: authenticated add with exact `feedbackDocData` succeeds; wrong-uid/rating/oversized comment denied; anonymous denied.
- **Effort:** S

### H-02 — Account deletion deletes only 5 paths; all synced study data and social/room docs are orphaned
- **Severity:** High
- **Category:** Privacy / data retention / account lifecycle
- **Locations:** `AccountMigrationManager.kt:534-572`; `ProgressSyncRepository.kt:241-259`
- **Evidence:** `deleteAllCloudData` deletes `users/{uid}/progress/*`, `users/{uid}/private/*`, `users/{uid}/referrals/*`, `leaderboard/daily/entries/{uid}`, `leaderboard/weekly/entries/{uid}`, then `users/{uid}`. Firestore does not cascade-delete subcollections. Never deleted: `users/{uid}/sync/state`, all 29 synced collections (`sessions`, `session_retros`, `notebook_pages`, `decks`, `mistakes`, `pyq_attempts`, `chapter_stats`, `formula_bank`, `mock_tests`, `bookmarks`, `lecture_recordings`, `student_context`, `lecture_checkpoints`, `cards`, `body_checkins`, `peer_pods`, `pod_memberships`, `pod_checkins`, `prefs`, etc.), `public_profiles/{uid}`, `native_presence/{uid}`, `friends/{uid}/list`, `friend_requests/*/incoming/{uid}`, `guilds`/`guild_invites`/membership docs, `doubts`/`answers`, `wall_of_shame`, `feedback`, `leaderboard/all_time/entries/{uid}`, `rooms` participants/members/whiteboard/signals.
- **Impact:** User-deleted account leaves personal study content, notebook pages, room history, profile, friends and public posts in Firestore indefinitely with orphaned UID. Violates Play User Data deletion expectations and the account screen's promise.
- **Fix:** Add a callable Cloud Function (admin SDK) `deleteUserData` that recursively deletes the user's subcollections and known top-level docs, deleting docs first then the user doc; call it from `deleteAccount` before `accounts:delete`. Also clear `ByokVault` (H-04) and local prefs. If staying REST-only, enumerate every collection in `deleteAllCloudData` including all sync collections and all-time leaderboard.
- **Verification:** Integration test/emulator: create docs in every collection, delete account, assert all paths 404 as admin; test MUST cover subcollections (the current code deletes the parent doc and would pass a naive parent-only check).
- **Effort:** M

### H-03 — Non-host room timer updates and joiner `memberUids` commits are denied by host-only room update rule
- **Severity:** High
- **Category:** Rules vs client / realtime room correctness
- **Locations:** `firestore.rules:642-662`; `RoomsViewModel.kt:1235-1255,1333`; `FirebaseRoomsRepository.kt:1193-1236,1342-1363`
- **Evidence:** Room `allow update` requires `isRoomHost(resource.data) || isAdmin()` (`firestore.rules:655-658`). `toggleRoomTimer` (`RoomsViewModel.kt:1235`) is not host-gated and calls `repository.updateRoomTimer(...)` (`:1253`), which PATCHes `timerState` + `updatedAt` (`FirebaseRoomsRepository.kt:1204-1236`). Every participant join calls `writeRoomMembership` → `updateRoomMemberUids` (`:1342-1363`), a `:commit` updating `memberUids` on the room doc, also denied for non-hosts. The denied responses return null/false and are swallowed (`request(...) != null`).
- **Impact:** Participant-started timers only propagate over WebRTC data channel to currently connected peers; late joiners/reconnect/Firestore-only sessions show stale timer state. `memberUids` fast path never grows beyond host, forcing `isRoomMemberFast` fallback (`exists` + `get` member + `get` participant) on whiteboard reads/writes. Silent functional bug plus extra reads/billing.
- **Fix:** Apply Change 3 in optimized rules (narrow member-only `timerState`/`updatedAt` diff). For `memberUids`: either stop client updates and derive membership from `members` docs, or write `memberUids` from a Cloud Function; if kept client-side, add a tightly diffed rule allowing only self add/remove where `request.auth.uid` matches the array delta, after verifying client ordering.
- **Verification:** Two-device test: host creates room, second user joins, second user toggles timer, third user joins after 10s and sees running state. Emulator test PATCH `timerState`/`updatedAt` as member succeeds; PATCH `title`/`hostUid` as member denied.
- **Effort:** S (timer rule) / M (`memberUids` cleanup)

### H-04 — Sign-out clears `AiKeyStore` but leaves `ByokVault` API keys on device
- **Severity:** High
- **Category:** Security / secrets lifecycle
- **Locations:** `AccountMigrationManager.kt:81-94`; `ByokVault.kt:77-115,155-181,210-239,257-274`; call sites `AiCompanionDrawer.kt:248,394,433,461,570,724,813`, `CopilotController.kt:30,77`, `AiDoubtViewModel.kt:213,228,437`, `LessonRepository.kt:17,37`, `MasteryRepository.kt:17-76`, `StudyCoach.kt:265`, `CaptureHubScreen.kt:65`, `NotesStudyLens.kt:53`, `LectureDigestScreen.kt:49`
- **Evidence:** `signOutToGuest` runs `AiKeyStore(context).clearAll()` (`AccountMigrationManager.kt:86`) only. `ByokVault` stores keys in `lockedin_byok_encrypted_vault` (plus legacy plaintext `lockedin_byok_fallback_vault`, `ByokVault.kt:80,110-112,155-181`) and exposes no clear-all call; `clearKey` removes one provider at a time (`:276-284`). AI features still read `ByokVault.getConfig` for Copilot, Doubts, Lessons, Mastery, Study Coach, Companion. Local Room data (notes/history) is also not cleared on sign-out — only on delete-account with `alsoDeleteLocal` (`AccountScreen.kt:167-170`).
- **Impact:** Next user/guest on a shared device inherits the previous user's paid API key and can spend their quota; legacy plaintext fallback keeps the key recoverable via backup (M-07). Sign-out is incomplete.
- **Fix:** Add `ByokVault.clearAll(context)` that clears encrypted provider keys/model/base URL entries, clears `FALLBACK_PREFS_NAME`, resets `cachedPrefs`/`legacyPlaintextDetected`; call from `signOutToGuest` and `deleteAccount`. Optionally show explicit "clear local data" option on sign-out.
- **Verification:** Instrumented/Robolectric: save key → sign out → assert `ByokVault.getConfig` unconfigured and fallback prefs empty; second sign-in must not auto-use old key.
- **Effort:** S

### H-05 — Four parallel sync engines own overlapping user data with independent conflict policies
- **Severity:** High
- **Category:** Data integrity / architecture
- **Locations:** `AccountSyncManager.kt:49-52,269,585,593-626`; `FirestoreSyncManager.kt:43-73,684-720`; `ProgressSyncRepository.kt:185-260,339-380`; `SyncRepository.kt:28-40,90-110,449-463`; `NativeMainActivity.kt:2723-2729,309`; `StudyHistoryStore.kt:355-356`; `AccountMigrationManager.kt:266-270,353-357`
- **Evidence:** On sign-in both `AccountSyncManager.onSignedIn` and `FirestoreSyncManager.onSignedIn` fire. `StudyHistoryStore` records a session then calls `AccountSyncManager.requestSync` and `SyncRepository.notifyLocalWrite` (which drives FirestoreSyncManager). `NativeMainActivity.onResume` calls `ProgressSyncCoordinator.retryNow`, `WeeklyReviewRepository.flushQueue`, and `AccountSyncManager.start`. `ProgressSyncCoordinator` observes `EconomyAndPetStore.state` and writes `/users/{uid}/progress/state`; `AccountSyncManager` writes economy in `/sync/state`; `FirestoreSyncManager` writes economy-adjacent prefs/sessions in subcollections; `SyncRepository` still contains legacy Drive sync payload keys (`streak_state`, `focus_goals`). Each engine has its own merge rules (LWW/max/append) and credentials (SDK session vs PresenceAuth REST tokens).
- **Impact:** Same data has multiple writers with different semantics (economy snapshot vs local account snapshot vs Firestore SDK); last writer wins across engines can resurrect deleted/old data, duplicate merge work, and burn battery/quota. Guest-to-account migration can be clobbered by a concurrent engine. Sync bugs are hard to reason about.
- **Fix:** Pick `FirestoreSyncManager` as the single signed-in source of truth; demote `AccountSyncManager` to a one-time importer or gate its start until migrated; fold `ProgressSyncCoordinator` economy into a single Firestore collection or pause it when Firestore sync is active; remove/stop legacy Drive-named payload writer. No rewrite required — just one orchestrator and one merge policy.
- **Verification:** Test on two devices: record session + coin award, sign out/in, verify one cloud representation and no resurrection after delete; unit test sync orchestrator only launches one engine per trigger.
- **Effort:** M/L

### H-06 — Delta sync cursors and conflict resolution use client wall-clock `updatedAtMs`, so clock skew silently drops remote data
- **Severity:** High
- **Category:** Data integrity / multi-device sync
- **Locations:** `FirestoreSyncManager.kt:122-165,234-237,400-423,684-790,956-1000`
- **Evidence:** Writes embed local `record.updatedAtMs` (`recordToMap` `:234-237`, split chunks `:138,151`, push sets `updatedAtMs = now` `:787`). Incremental pull uses `colRef.whereGreaterThan("updatedAtMs", lastColSyncMs)` (`:974`) and client filter `shouldDownload(rec.updatedAtMs, lastColSyncMs)` (`:988`). Per-collection cursor is persisted at `markSyncComplete` and built from max downloaded `updatedAtMs` (`:991`). Conflict decisions compare `l.updatedAtMs > c.updatedAtMs` and merged timestamp is `maxOf` (`:400-423`).
- **Impact:** Device B with clock +10 min writes a doc with future timestamp; device A stores that as cursor and subsequently never pulls legitimate later writes whose timestamps are earlier than the future value. Conversely a slow clock loses every merge. Split deck parts rely on base doc timestamp, amplifying loss. No server time is consulted.
- **Fix:** Use Firestore server timestamps or a per-user monotonic revision counter (transaction increments `users/{uid}/sync_meta.rev`; docs carry `rev`) and query `rev > cursor`; or at minimum compare against server `request.time` in rules/triggers and clamp local timestamps. Add unit tests for ±skew cases.
- **Verification:** Emulator/unit: write docs with timestamps T+600000 and T+1000 from two clients; assert both pulled regardless of device clock. Real-device test with manual clock changes.
- **Effort:** M

### M-01 — `WeeklyReviewRepository.flushQueue` treats Firestore local-cache success as server ack and grows queue unbounded
- **Severity:** Medium
- **Category:** Correctness / offline queue
- **Locations:** `WeeklyReviewRepository.kt:79-145`; `WeeklyReviewLogic.kt:58-70`; `NativeMainActivity.kt:505,2724`
- **Evidence:** `flushQueue` only registers `addOnSuccessListener` (`:137-140`); Firestore SDK with local persistence resolves `add()` on cache write, removing the entry from the SharedPreferences queue before the server accepts it. No `addOnFailureListener` exists (even in `submit` failure re-queues, but flushQueue's removed entries rely on success). `enqueue` appends without a cap (`WeeklyReviewLogic.kt:58-70`). `flushQueue` is called on every cold start and every onResume.
- **Impact:** On flaky networks/permission errors feedback is lost from the queue while the UI says submitted; retries hit denied rules forever when rules aren't deployed (H-01). Queue JSON can grow with repeated failed submissions.
- **Fix:** Use server acknowledgement (`addOnFailureListener` re-queues, and only remove on success after checking metadata/serverTimestamp, or use a transaction/set with merge and `setSnapshot` metadata check); cap queue length (e.g., 10) and drop duplicate/old entries; don't flush on every resume.
- **Verification:** Unit test with fake bootstrap/emulator: offline add resolves locally but entry stays queued; simulated PERMISSION_DENIED keeps entry. Assert queue JSON capped.
- **Effort:** S

### M-02 — Any authenticated user can read any `users/{userId}` doc and query the users collection
- **Severity:** Medium
- **Category:** Privacy / IDOR
- **Locations:** `firestore.rules:574-575`; `firestore.rules:143-193` (`isValidUser`); `ReferralRepository.kt:185-210` (runQuery over `users` by `inviteCode`)
- **Evidence:** `allow read: if isAuthenticated();` on `users/{userId}`. Documents contain display name, call sign, photo URL, subject goal, streak/xp/coins/minutes, unlocked badges/themes/pets, invite code, `referredByUid`, `referralCount`. `findUidByInviteCode` intentionally runs a collection query on `users`, which requires the broad read rule.
- **Impact:** Enumerating user profiles and referral graph; invite codes allow referral spam; privacy exposure beyond what `public_profiles` was created for.
- **Fix:** Introduce a callable `resolveInviteCode(code)` Cloud Function and change `users/{uid}` read to `isOwner(uid) || isAdmin()` in a follow-up release. Do NOT ship that tightening alone (DNS-01).
- **Verification:** After migration: emulator test non-owner read denied; referral code claim flow works via callable; device test referral sync still awards coins.
- **Effort:** M

### M-03 — Private room metadata and participant rosters readable by any authenticated user; privacy enforced only client-side
- **Severity:** Medium
- **Category:** Privacy / access control
- **Locations:** `firestore.rules:642-646,663-664,228,257-258`; `FirebaseRoomsRepository.kt:223-226,406,663-740`
- **Evidence:** `rooms/{roomId}` read is `isAuthenticated()`; `participants/{participantId}` read is also `isAuthenticated()`. Client fetches rooms then filters `visiblePublicRooms(rooms) = rooms.filterNot { it.isPrivate }` (`FirebaseRoomsRepository.kt:226,406`), so private room docs already reached the device. Rules allow `passcode`/`passcodeHash` fields on rooms and `isValidRoom` doesn't prevent them; participants contain `userId`, `displayName`, `studyIntent`, `initials`.
- **Impact:** Any signed-in user can enumerate private rooms (names, host, memberUids, timer state, passcode if legacy writers populated it) and see who is studying where. Room codes/passcodes in legacy `legacy/js/webrtc-room.js` remain relevant only for old docs but readable.
- **Fix:** Long-term split room directory (public index collection) from private room docs and scope participant reads to room members. Until then keep read rule (DNS-02) and avoid writing passcode fields; stop returning private rooms to clients that don't need them. Do not tighten `rooms` read without migrating `joinRoomByCode` and directory listing.
- **Verification:** After split-index refactor: emulator test user listing public rooms only returns public docs; direct get private room denied unless member/valid code path; device test join-by-code works.
- **Effort:** M

### M-04 — `rooms/{roomId}/events` readable/writable by any authenticated user with arbitrary payload map
- **Severity:** Medium
- **Category:** Rules validation / spam surface
- **Locations:** `firestore.rules:722-731,385-396`; `FirebaseRoomsRepository.kt:641-661`
- **Evidence:** `events` `allow read: if isAuthenticated()`, `allow create: if isAuthenticated() && isValidRoomEvent(...)` with no membership check; `isValidRoomEvent` allows any `payload` map and `targetUserId` string. Only native writer is `reportPeerOrPod` (`FirebaseRoomsRepository.kt:641-661`) which is called from an active room; repo also reports `POD_REPORT`; there is no native reader in the Kotlin code.
- **Impact:** Any auth user can flood any room's events with 500-char messages/arbitrary maps and read events of rooms they're not in; storage/abuse and report spoofing (targetUserId arbitrary; senderName client-supplied).
- **Fix:** Verify legacy consumers of `events`; if none, restrict read to `isAdmin()` and validate write payload (type allowlist, payload key/size caps, targetUserId must exist as participant or omit). If legacy web reads events, restrict read to `isRoomMemberFast(roomId)` and add member freshness handling for reports (DNS note).
- **Verification:** Emulator tests: non-member event write/read; oversized payload denied; device report flow still works with member rule if applied.
- **Effort:** S/M

### M-05 — Leaderboard entries are owner-writable via direct REST fallback; points/minutes are client-trusted
- **Severity:** Medium
- **Category:** Integrity / anti-cheat
- **Locations:** `firestore.rules:834-846`; `LeaderboardRepository.kt:112-147,172-253,300-316`
- **Evidence:** Rules allow `create, update` on `leaderboard/{entryType}/entries/{userId}` if `isOwner(userId)` with schema validation only. Client computes minutes/points locally (`recordFocusSession`, `getLocalSelfEntry`) and `pushEntryWithRouting` falls back from callable `updateLeaderboardEntry` to direct REST PATCH when the callable fails/errors (`:112-147`).
- **Impact:** Any modified client/rooted device can set `minutes`/`points` up to rules caps (10,000,000) and `phoneDownMinutes`, polluting daily/weekly leaderboards; fallback makes it trivial.
- **Fix:** Keep callable as sole writer once fallback is replaced with retry; change rules to admin-only (`allow write: if isAdmin()`) only after client stops direct writes (DNS-03). Add server-side validation of session totals in CF if possible.
- **Verification:** Emulator: direct owner write denied after migration; device test offline session still appears after CF retry.
- **Effort:** M

### M-06 — `doubts` update lets any authenticated user self-assign `solverUid` and take over a doubt
- **Severity:** Medium
- **Category:** IDOR / rules logic
- **Locations:** `firestore.rules:770-809,467-504`
- **Evidence:** Update rule allows if `'solverUid' in request.resource.data && solverUid == request.auth.uid` (`firestore.rules:775,787`), so any auth user can PATCH a doubt setting `solverUid` to themselves and then edit it. No Kotlin call site writes `solverUid` (`grep -rn solverUid android-twa/app/src/main/java` returns none); field appears legacy/web-facing. `isValidAnswer` does not check `answerId`/`doubtId` match the document path (`firestore.rules:489-504`), and `isValidDoubt` does not verify `doubtId` matches path (`firestore.rules:467-487`).
- **Impact:** Content hijack/tampering of other users' doubts; answer/doubt path mismatch enables spoofed references.
- **Fix:** Remove the self-claim clause; only author/admin or server-side callable should set `solverUid`; validate path IDs in emulator tests. Verify legacy web does not depend on client solverUid claim before deploy.
- **Verification:** Emulator: non-author update with solverUid change denied; answers/doc ids mismatch denied; legacy web smoke test.
- **Effort:** S/M

### M-07 — `allowBackup="true"` with no backup rules backs up secrets/plaintext prefs and breaks encrypted prefs on restore
- **Severity:** Medium
- **Category:** Security / backup / restore
- **Locations:** `AndroidManifest.xml:64`; `ByokVault.kt:80,110-112`; `PresenceAuth.java:29`; `CrashLogger.java:37-40`; `FirestoreSyncManager.kt:457`; `AppDatabase` Room DB
- **Evidence:** No `android:dataExtractionRules` or `android:fullBackupContent` declared. Auto Backup covers SharedPreferences (including legacy `lockedin_byok_fallback_vault`, `lockedin_presence_prefs` API key/UID/guest UID, leaderboard/focus prefs), Room DB (all notes/history), and filesDir crash logs. EncryptedSharedPreferences ciphertext is backed up but Android Keystore master key is not restorable cross-device, so restored `EncryptedSharedPreferences` can throw/be unreadable (`PresenceAuth.java:105-111`, `ByokVault.kt:197-203`).
- **Impact:** Seed/user data and plaintext keys can leak into cloud backup; restored devices may lose encrypted token/BYOK access and crash on unreadable prefs; crash logs copied.
- **Fix:** Add `res/xml/backup_rules.xml` + `data_extraction_rules.xml` excluding `shared_prefs/lockedin_presence_encrypted_prefs.xml`, `shared_prefs/lockedin_byok_encrypted_vault.xml`, `shared_prefs/lockedin_byok_fallback_vault.xml`, `shared_prefs/lockedin_presence_prefs.xml`, and `files/crash`; decide whether Room DB should migrate via Firestore instead of device backup. Reference rules from manifest.
- **Verification:** `adb shell bmgr backupnow app.omkar.lockedin` + restore test on second device; inspect backup XML excludes; app opens without Keystore exception.
- **Effort:** S

### M-08 — `ByokVault.getConfig` creates EncryptedSharedPreferences/MasterKey synchronously inside composables (main thread)
- **Severity:** Medium
- **Category:** Performance / startup / jank
- **Locations:** `ByokVault.kt:197-214,219-250`; call sites `AiCompanionDrawer.kt:248,394,433,461,570,724,813`, `CaptureHubScreen.kt:65`, `NotesStudyLens.kt:53`, `LectureDigestScreen.kt:49`, `CopilotController.kt:30`, `JarvisCheckInPrompt.kt:19`, `LessonRepository.kt:17`, `MasteryRepository.kt:17`
- **Evidence:** `getConfig` → `readablePrefs` → `encryptedPrefs` builds `MasterKey`/loads Android Keystore and constructs `EncryptedSharedPreferences` lazily on first call (`:197-214`). Multiple composables call `ByokVault.getConfig(context)` directly in composition (some inside `remember`, most not), so the first render of AI features performs Keystore + disk I/O on main thread.
- **Impact:** Visible first-frame jank/ANR risk on Vivo Y33s (slow Keystore) when opening Copilot/Doubt/Capture/Study Lens/Lecture Digest; repeated calls across screens touch prefs on main.
- **Fix:** Initialize vault on `Dispatchers.IO` during startup/cold-start cache and expose a `StateFlow<ByokConfig?>`/suspend loader; composables collect cached config, never call `getConfig` synchronously. Make `encryptedPrefs` creation off-main only.
- **Verification:** Macrobenchmark/StrictMode on Y33s: no disk/Keystore on main during AI screen first frame; add Robolectric test if feasible.
- **Effort:** S

### M-09 — `InkRenderer` rebakes full-screen bitmap + replays every stroke on every 32px pan/zoom bucket, undo, erase, highlighter
- **Severity:** Medium
- **Category:** Performance / memory / notebook hot path
- **Locations:** `InkRenderer.kt:919-1043,757-775,1025`; call site `NotebookScreen.kt:3308-3345`
- **Evidence:** `viewportKey = "$canvasSize:$pageTemplate:$lodBucket:${(panOffsetX / 32f).toInt()}:${(panOffsetY / 32f).toInt()}:${(zoomScale * 10f).toInt()}"` (`:919`); `LaunchedEffect(strokes, canvasSize, density, viewportKey)` (`:921`) falls back to `val bitmap = ImageBitmap(canvasSize.width, canvasSize.height)` (`:1025`) and loops all visible strokes (`:1030-1042`). `canIncrementalAppend` only accepts same viewport + exactly one new non-highlighter stroke (`:757-775`), so pan/zoom/undo/erase/highlighter force full rebuilds. Eraser invokes `onEraseStroke` per hit (`:1078-1088`) causing repeated full rebakes.
- **Impact:** On Y33s full-screen bitmap allocations (several MB each) plus full Path rebuilds per 32px pan step → jank, GC churn, possible OOM on dense pages; pinch zoom rebakes at every zoom bucket change.
- **Fix:** Render static ink bitmap in a fixed content space and transform it with the same `translate/scale` as the canvas during pan/zoom instead of rebaking for viewport changes; tile or dirty-region rebake for erase/undo; keep incremental append for new strokes. Add tile/cache eviction by viewport.
- **Verification:** Macrobenchmark/`FrameTimingMetric` on Y33s panning 200-stroke page; assert no full-bitmap allocation in pan path and no dropped frames; unit-test viewport cache logic.
- **Effort:** M

### M-10 — Wet ink outline is rebuilt O(n²) per stroke and allocates dash `PathEffect` every frame
- **Severity:** Medium
- **Category:** Performance / input latency
- **Locations:** `InkRenderer.kt:1205-1257` (`WetOutlinePathCache.getOrBuild`), `:1137` (eraser cursor), `:1193` (prediction dash), `:1160-1175` (wet draw)
- **Evidence:** On every new pointer sample, `getOrBuild` calls `InkGeometry.buildOutlinePolygonForSamples(points = activePoints, ...)` (`:1239-1245`) over the entire accumulated stroke, then rebuilds the full Path. The dirty check only skips frames with no new samples. Draw scope creates `PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)` for eraser cursor (`:1137`) and `floatArrayOf(8f, 6f)` for prediction (`:1193`) on each draw frame.
- **Impact:** Long strokes (student writing equations) degrade input latency quadratically on Y33s; per-frame allocations add GC pressure while drawing/erasing.
- **Fix:** Cache outline prefix and append only the new tail segment(s) to the Path (or draw last ~N points wet); hoist dash PathEffects into `remember`/top-level constants; avoid rebuilding on unchanged tail. Preserve OIIX/stroke UUID contracts (do not touch stroke model or recognizer bindings).
- **Verification:** Microbenchmark `buildOutlinePolygonForSamples` for 1k/5k points; on-device long-stroke latency trace; unit test cached path equals full rebuild.
- **Effort:** M

### M-11 — CI silently skips Firestore rules deployment when secrets are missing and only deploys on rules-file changes
- **Severity:** Medium
- **Category:** Release / deployment drift
- **Locations:** `.github/workflows/firestore-rules.yml:5-10,25-39`; `.github/workflows/android-release.yml:170-183`
- **Evidence:** Both workflows run `echo "Skipping firestore.rules deploy ..."` when neither `FIREBASE_SERVICE_ACCOUNT` nor `FIREBASE_TOKEN` is configured, exiting successfully. Rules workflow triggers only on pushes touching `firestore.rules`/`firebase.json`/`.firebaserc` (or manual dispatch), not after secret fix or app release. Likely explains `session_retros` PERMISSION_DENIED despite allowlist (`firestore.rules:630`).
- **Impact:** Production rules can silently lag repository rules; new features (e.g., feedback, timer fix) appear broken with no CI failure; security fixes may never reach production.
- **Fix:** Fail (or mark release blocked) when rules deployment is skipped on main; add a post-deploy verification step using Firebase Rules REST API/emulator tests; trigger on workflow changes/secret rotation; document required secrets in release builder.
- **Verification:** Simulate missing secret in CI branch → job fails; after deploy, emulator/contract test confirms `session_retros` write succeeds.
- **Effort:** S

### M-12 — Mid-stroke rotation/split-screen resize commits stroke with new canvas dimensions
- **Severity:** Medium
- **Category:** Edge case / input correctness
- **Locations:** `AndroidManifest.xml:144` (`configChanges` includes orientation/screenSize), `InkRenderer.kt:896-912,1070-1097`, `NotebookScreen.kt:3314-3318`, `NativeMainActivity.kt:2710-2723`
- **Evidence:** Activity handles config changes without recreation; `activePoints` store absolute pixel coordinates from the old canvas size (`InkRenderer.kt:1075-1097`). On rotation/split-screen `canvasSize` updates via `onSizeChanged` (`:1110-1116`), changing layout/redraw, but `activePoints` are not re-normalized or cancelled. On pen-up, `NotebookScreen` normalizes `completed.points` using the *current* `canvasSize.width/height` (`:3314-3317`), so pre-resize points are interpreted in the new coordinate space.
- **Impact:** Ink jumps/scales to wrong location when rotating, entering split-screen, or resizing freeform/MultiWindow mid-stroke; persisted note stroke is malformed.
- **Fix:** Store the start canvas size with active stroke; on `canvasSize` change either cancel active stroke (restore last committed state) or rescale `activePoints` from old→new size before drawing/commit; add `key(canvasSize)` guard if appropriate.
- **Verification:** Instrumented/Robolectric test: start stroke at 800x360, resize to 360x800, finish; assert normalized positions relative to original frame or stroke cancelled. Manual rotation mid-stroke on both devices.
- **Effort:** S

### M-13 — Account snapshot sync silently drops oldest study days when exceeding 900k payload cap
- **Severity:** Medium
- **Category:** Data integrity / silent truncation
- **Locations:** `AccountSyncManager.kt:637-648`; `firestore.rules:561-568` (`payload <= 900000` chars)
- **Evidence:** `encodeSnapshot` loops `while (true)`, and when encoded length exceeds `MAX_PAYLOAD_CHARS`, calls `AccountSyncMerge.dropOldestStudyDay(current)` until it fits or throws ("Study history is too large to sync in one document"). No user warning/telemetry.
- **Impact:** Long-tenured students silently lose the oldest synced days from cross-device snapshot merge; local Room data may still have them but cloud copy shrinks, so fresh installs miss early history. Interacts with H-05 duplicate sync sources.
- **Fix:** Move study history to paginated `sessions` collection under FirestoreSyncManager (already exists) and keep snapshot only for settings/economy; or chunk snapshot; never silently drop — surface warning + migration. Until fixed, make drop log/telemetry and keep full local copy.
- **Verification:** Unit test oversized snapshot asserts no silent drop (or explicit migration path); device test with large history checks all days present on second device.
- **Effort:** M

---

## Part C — Data Integrity & Sync (cross-cutting call-site matrix)

Firestore collection → rule → native writer/reader alignment (HEAD 8c4c2451):

| Collection | Rules block | Native call site | Status |
|---|---|---|---|
| `users/{uid}` | `firestore.rules:574-588` | `ReferralRepository.kt:153-184,235-248`; queries `ReferralRepository.kt:185-210` | Valid, broad read (M-02) |
| `users/{uid}/private/*` | `:590-600` | `ProgressSyncRepository.kt:252-253`, `PresenceAuth` | Valid |
| `users/{uid}/referrals/*` | `:602-614` | `ReferralRepository.kt:217-231` | Valid on create; update false |
| `users/{uid}/progress/*` | `:616-618` | `ProgressSyncRepository.kt:210-260` | Valid, no schema validation |
| `users/{uid}/sync/state` | `:620-624` | `AccountSyncManager.kt:585,618-626` | Valid (900k cap → M-13) |
| `users/{uid}/{29 collections}/*` | `:626-638` | `FirestoreSyncManager.kt:43-73,942-1000` | Exact 29↔29 match |
| `rooms/{roomId}` | `:642-660` | `FirebaseRoomsRepository.kt:493-625,1193-1236,1356-1363` | Host-only update breaks non-host timer/memberUids (H-03) |
| `rooms/{roomId}/participants` | `:663-677` | `FirebaseRoomsRepository.kt:1240-1330` | Valid; broad read (M-03) |
| `rooms/{roomId}/members` | `:679-686` | `FirebaseRoomsRepository.kt:1342-1354` | Valid |
| `rooms/{roomId}/connections` | `:688-720` | `FirebaseRoomsRepository` peer signals | Valid |
| `rooms/{roomId}/events` | `:722-731` | `FirebaseRoomsRepository.kt:641-661` | Any-auth write/read (M-04) |
| `rooms/{roomId}/messages` | `:734-749` | `FirebaseRoomsRepository` | Valid member gate |
| `rooms/{roomId}/whiteboard` | `:751-766` | `FirebaseRoomsRepository.kt:955-990` | Valid (`isRoomMemberFast` fallback) |
| `doubts` / `answers` | `:770-809` | No native writer found in Kotlin for `solverUid` | solverUid IDOR (M-06) |
| `wall_of_shame` | `:811-832` | legacy/analytics path | Valid |
| `leaderboard/{daily,weekly,all_time}/entries/{uid}` | `:834-846` | `LeaderboardRepository.kt:300-316` | Owner write (M-05); deletion misses `all_time` (H-02) |
| `native_presence/{uid}` | `:850-853` | `PresenceReporter` / legacy web | Valid |
| `public_profiles/{uid}` | `:856-859` | `FriendsRepository.kt:397-410` | Valid |
| `friend_requests/{to}/incoming/{from}` | `:862-865` | `FriendsRepository.kt:459-462` | Valid |
| `friends/{uid}/list/{friendUid}` | `:868-871` | Created by `functions/index.js:208-209`; read `FriendsRepository.kt:653` | Valid (client create false by design) |
| `guilds` / `members` / `guild_invites` | `:874-896` | `GuildRepository.kt` | Valid; join writes invite lookup |
| `pyq_bank`, `pyq_custom`, `youtube_channels`, `exam_demand` | `:899-930` | `PyqBankStore` local; `exam_demand` no native writer found | `exam_demand` ballot stuffing (L-05) |
| `feedback` | **missing** | `WeeklyReviewRepository.kt:112,135` | **Denied (H-01)** |

---

## Part D — Performance & Resource Use

See M-08 (BYOK Keystore on main thread), M-09 (InkRenderer full rebake), M-10 (wet outline O(n²) + dash allocations). Additional measured/structural observations (supporting, not re-counted as separate findings):

- `Application.onCreate` installs App Check, starts `OfflineStateManager` (connectivity + `AutoSyncTrigger.start`) synchronously before first frame (`Application.java:25-34`, `OfflineStateManager.kt:27-30`); AndroidX Startup runs CrashLogger → Crashlytics → StorageMigrator → ColdStartCache prewarm (`AppInitializers.kt:10-62`). ColdStartCache is deferred post-first-frame (`Application.java:30-33`) — good. `NativeMainActivity.onResume` triggers `aiDoubtViewModel.refreshConfigAndStream`, `usageViewModel.refresh`, `calendarViewModel.refresh`, `ProgressSyncCoordinator.retryNow`, WeeklyReview flush, and `AccountSyncManager.start` (`NativeMainActivity.kt:2710-2733`); combined with H-05 this is a heavy per-resume fan-out on Y33s — verify via macrobenchmark.
- `InkRenderer.kt:353-850` is a second, unused 500-line legacy implementation (L-01) that can be dropped to cut maintenance/test surface.
- Build includes `ui-tooling-preview` in release (`build.gradle:207`) and `ui-tooling` debug-only (`:243`), assets `1.2M` + `res 2.0M` + data `476K`; not critical, measure release APK size per ABI.

---

## Part E — Correctness, UX & Edge Cases

- H-03 (timer/memberUids), M-12 (mid-stroke resize), M-01 (queue semantics), M-13 (silent day drop) cover core edge failures.
- `MicroRetro` writes `users/{uid}/session_retros/{sessionId}` (`MicroRetro.kt:27,50`); rule exists (`firestore.rules:630`); PERMISSION_DENIED = stale deploy (M-11), not code bug. No code change required beyond deploying rules.
- `WeeklyReviewRepository.submit` marks submitted before fire-and-forget write (`WeeklyReviewRepository.kt:81`): even when queued, `shouldShow` returns false because `submittedKey` set; user is never asked again that day/week but feedback stays queued — acceptable only after H-01/M-01.
- `ReferralRepository.syncReferrerRewards` returns `0` on any `fetchReferralCount` failure (`ReferralRepository.kt:137-138`), including transient network/PERMISSION_DENIED; silently suppresses rewards until next sync; no user feedback. Low risk, worth a diagnostic log/status when rules deployment fixed.
- `FocusBridgeActivity.PWA_BASE_URL = "https://localhost/locked-in-study/index.html"` (`FocusBridgeActivity.java:19,130,166`) is a leftover TWA return URL; `NativeMainActivity` ignores the host and only matches focus widget prefixes (`NativeMainActivity.kt:2602-2616`), so redirectBack is effectively dead UI path.
- `AccountMigrationManager` still stores/removes `KEY_DRIVE_ACCESS_TOKEN` (`:34,67-76,91`) and sync UI uses `DriveSyncStatusKind`/Drive copy (`SyncRepository.kt:76`, `FirestoreSyncManager.kt:684+`) while actual backend is Firestore; stale naming can mislead users/support. Low hygiene.
- Manifest declares `REQUEST_INSTALL_PACKAGES`, `SYSTEM_ALERT_WINDOW`, `PACKAGE_USAGE_STATS`, `CAMERA`, `RECORD_AUDIO`, `READ_CALENDAR`; ensure Play policy declarations/updater signature verification for `REQUEST_INSTALL_PACKAGES` before release (device/policy verification debt).
- Room DB at version 17 with explicit migrations 1→17 and `exportSchema=true` (`AppDatabase.kt:45-46,446-462`); no destructive fallback found — good. No Firestore↔Room drift guard tests; see L-03.

---

## Part F — Testing, Hygiene & Maintainability

- 356 unit/Robolectric/golden test files exist; CI runs `:app:testDebugUnitTest` + `lintDebug` (`.github/workflows/android-unit-tests.yml`), screenshot goldens 96 via Roborazzi. Coverage is strong for pure logic/ink/landscape/rooms rules helpers.
- **Gap:** no Firebase emulator/rules integration tests; `RulesSecurityTest.kt:19-56` only asserts substrings/braces/collection names, so missing `feedback` rule (H-01), host-only room timer (H-03), solverUid (M-06), deletion coverage (H-02) and `memberUids` denial all pass CI. Add a `firebase-tools emulator` rules test workflow using the client payload shapes.
- **Gap:** no instrumentation tests for exported deep links (B-01), backup/restore (M-07), cross-device sync (H-05/H-06), or real-device perf (M-09/M-10). Device-test debt table above is required.
- L-01..L-08 below cover dead code, drift, exported surface, rule untested paths.

### L-01 — Legacy unused `InkRenderer` overload duplicates ~500 lines
- **Severity:** Low
- **Category:** Dead code / maintainability
- **Locations:** `InkRenderer.kt:353-850` (unused), `:862` (used); only call site `NotebookScreen.kt:3308`
- **Evidence:** Only the second overload has `penStyle`, `viewportKey`, `isEnabled`, etc., and is the one called by `NotebookScreen`. First overload still references old params and its own drawing loop.
- **Impact:** Duplicate ink draw logic risks fixes applied to the wrong overload; extra compile/test surface.
- **Fix:** Delete first overload after confirming no reflective/test callers (`grep "InkRenderer("` shows one call site). Do not touch optimized overload contracts/OIIX bindings.
- **Verification:** Compile + full unit/screenshot suite.
- **Effort:** S

### L-02 — `SyncRepository.resolveConflict(choice)` ignores the selected resolution choice; dead conflict API
- **Severity:** Low
- **Category:** Dead/half-wired API
- **Locations:** `SyncRepository.kt:45,457-460`; no callers outside file (grep `ConflictResolutionChoice`/`resolveConflict` in `ui/` returns none); `FirestoreSyncManager.kt:884-890` only clears `conflict = null` after sync
- **Evidence:** `@Suppress("UNUSED_PARAMETER") choice` and both branches call `FirestoreSyncManager.syncNow(...)`.
- **Impact:** If any future UI reconnects conflict dialog, both "keep local" and "use cloud" behave identically; confusion.
- **Fix:** Remove dead enum/function or implement real resolution by passing choice into `FirestoreSyncManager` and apply/merge accordingly.
- **Verification:** grep callers; unit test if implemented.
- **Effort:** S

### L-03 — Dead `COLLECTION_STREAK_STATE` constant and legacy sync key drift
- **Severity:** Low
- **Category:** Hygiene / schema drift
- **Locations:** `FirestoreSyncManager.kt:37,43-73`; `SyncRepository.kt:90-110,479`
- **Evidence:** `COLLECTION_STREAK_STATE = "streak_state"` declared but not in `COLLECTIONS` or rules allowlist; legacy `SyncRepository` still lists `streak_state` and `focus_goals` (plural) while Firestore codec uses `focus_goal` (singular).
- **Impact:** Future contributor may wire `streak_state` to Firestore and hit denied rules; naming drift confuses migration.
- **Fix:** Remove unused constant; align legacy snapshot keys with Firestore names or mark legacy-only in comments.
- **Verification:** grep production usage; unit test codec collects match rules list.
- **Effort:** S

### L-04 — Exported receivers/services without explicit permission hardening
- **Severity:** Low
- **Category:** Exported surface
- **Locations:** `AndroidManifest.xml:129-136` (`PresenceBootReceiver exported=true`), `:208-214` (`FocusSoundscapeService exported=true`), `PresenceBootReceiver.java:11-15`
- **Evidence:** `PresenceBootReceiver` exports boot receiver without permission (it self-filters protected BOOT_COMPLETED/QUICKBOOT actions, low exploitability); `FocusSoundscapeService` exported true with `MediaSessionService` intent filter and no permission; Media3 controller connection checks are not configured by intent filter alone.
- **Impact:** External apps can bind/inspect media session service or send receiver intents (filtered); unnecessary attack surface.
- **Fix:** Set `exported="false"` for boot receiver (BOOT_COMPLETED is delivered to manifest receivers regardless) and `FocusSoundscapeService` unless Android Auto/system controller binding is required; if required, override `onConnect` to validate controller package/signature.
- **Verification:** Manifest merger check + adb `am startservice`/sendBroadcast from external shell UID.
- **Effort:** S

### L-05 — `exam_demand` update allows unlimited unauthenticated-by-identity increments per user
- **Severity:** Low
- **Category:** Rules abuse
- **Locations:** `firestore.rules:918-931`
- **Evidence:** Any authenticated user may update if `count == resource.data.count + 1`; no per-user dedupe document, no `examId` membership check; repeated vote stuffing across users/devices possible. No native writer found in Kotlin for `exam_demand`.
- **Impact:** Polluted demand leaderboard / write cost.
- **Fix:** If used by legacy web, add per-user vote doc `exam_demand/{examId}/votes/{uid}` created once and increment via transaction/callable; otherwise disable writes.
- **Verification:** Verify caller first; emulator test duplicate vote denied.
- **Effort:** S

### L-06 — `FocusBridgeActivity` returns to obsolete `https://localhost` TWA URL
- **Severity:** Low
- **Category:** Dead code / UX
- **Locations:** `FocusBridgeActivity.java:19,130,166`
- **Evidence:** `PWA_BASE_URL = "https://localhost/locked-in-study/index.html"` used for `redirectBackWithStatus/Allowlist`; TWA/web app retired per project docs; NativeMainActivity ignores non-widget URIs (`NativeMainActivity.kt:2602-2616`).
- **Impact:** Dead redirect path, confusing future maintenance.
- **Fix:** Remove redirect helpers or return to explicit NativeMainActivity intent with known extras; tie into B-01 hardening.
- **Verification:** Compile, grep no localhost URL.
- **Effort:** S

### L-07 — Admin email/config duplicated; hardcoded Firebase web config + committed google-services.json
- **Severity:** Low
- **Category:** Config drift / repo hygiene
- **Locations:** `firestore.rules:14-18` (`omkarpatel082010@gmail.com` hardcoded); `android-twa/app/build.gradle:61,69` (`ADMIN_EMAIL` env, default `""`); `EconomyAndPetStore.kt:581-583`; `FirebaseRoomsRepository.kt:96-97`; `ReferralRepository.kt:22`; `LeaderboardRepository.kt:95-99`; `android-twa/app/google-services.json` tracked (`git ls-files`)
- **Evidence:** Rules admin identity is fixed email; app admin gating depends on build-time env secret that may be empty in CI/local (then admin UI diverges from rules). Firebase Web API key/project ID repeated in at least 3 repositories plus committed google-services.json; App Check provider installed client-side only (`AppCheckInitializer.java:23-28`), enforcement/API-key restriction not verifiable from repo.
- **Impact:** Admin features silently unavailable/mismatched if secret missing; public client key expected but key restrictions and App Check enforcement must be verified in Firebase console; rotation requires code edits in 3+ files.
- **Fix:** Centralize `PROJECT_ID`/`WEB_API_KEY` in a single config object/BuildConfig; document/mirror admin email as a shared secret or custom claim (`request.auth.token.admin == true`); add CI check that Firebase console App Check enforcement/API key restrictions are documented; consider moving google-services.json to env materialization (build.gradle already supports `FIREBASE_GOOGLE_SERVICES_JSON` at `:22-31`).
- **Verification:** Build with/without env; grep constants; admin flow test with rules.
- **Effort:** S

### L-08 — Rules test coverage is substring-only; no emulator validation of client payloads
- **Severity:** Low
- **Category:** Test gap
- **Locations:** `RulesSecurityTest.kt:19-56`; `.github/workflows/android-unit-tests.yml`
- **Evidence:** Tests assert braces/version and presence of helper names/collection strings; they don't parse or execute rules. Missing `feedback` match, room timer update denial, `memberUids` denial, `solverUid` IDOR and incomplete deletion all pass.
- **Impact:** Rules drift/regressions ship green; production denial discovered by users (already happening with `session_retros`/`feedback`).
- **Fix:** Add Node/Jest rules-unit-testing using `@firebase/rules-unit-testing` + emulator with payloads copied from Kotlin writers; test every matrix row; add a test asserting every `FirestoreDocCodec.COLLECTIONS` entry has a matching rule.
- **Verification:** CI runs emulator tests on rules PRs; test fails if `feedback` rule removed.
- **Effort:** M

---

## Final

Audit complete. 28 findings: 1 blocker, 6 high, 13 medium, 8 low. Optimized firestore.rules included. DO-NOT-SHIP rules: 5. Top ROI item: R1.
