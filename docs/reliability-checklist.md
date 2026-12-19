# Reliability Checklist & Findings (Milestone A / v3.0.7)

## 5a. Force-Kill Survivability (Manual Device Checklist)

Run on a real device (recommended: primary device + Vivo Y33s):

1. Start a 25-minute Pomodoro focus session on `FocusHomeScreen`.
2. Force-stop the app (`Settings → Apps → LockedIn → Force Stop`, or swipe from recents after lock) at:
   - [ ] **3 seconds** elapsed
   - [ ] **10 seconds** elapsed
   - [ ] **60 seconds** elapsed
3. Reopen the app after 15–30 seconds and verify:
   - [ ] Session anchor is restored and timer resumes from the expected remaining time.
   - [ ] Streak count is unaffected (no double-count, no premature reset).
   - [ ] No partial/corrupt session log is written before completion.
   - [ ] After letting the timer reach `00:00`, the completed session appears once in Study History.
4. Repeat once with a completed timer expiring while the app is dead:
   - [ ] Reopening records the completed session once via `recordCompletedSessionFromAnchor` and clears the anchor.

## 5c. Backup / Restore Notes

- CSV export/parse round-trip is covered by `BackupRoundTripTest` (pure JVM).
- PDF export is rendered via Android `PdfDocument` and is **manual-only** (not machine-parseable in JVM tests): verify headings, totals, and mistake rows visually when exporting from Settings.

## 5e. Phase 1 `StorageMigrator` >100-Row Skip Behavior (Documented, Deferred to Sprint 3)

- `StorageMigrator.MAX_ROWS_PER_BLOB = 100`.
- When a legacy SP blob (e.g., `study_sessions_json`) contains **more than 100 entries**, `StorageMigrator.migrate(...)` catches `RowLimitExceededException`, records the blob name in `MigrationReport.rowLimitExceeded` and `MigrationReport.failedBlobs`, **does not** set that blob's `migration_v1_done_*` flag, and leaves SP intact so the user loses no data.
- Covered by `MigrationPathTest`. Do **not** change this threshold in Milestone A — full SP→Room migration is deferred to Sprint 3.
