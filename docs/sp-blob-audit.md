# SharedPreferences Blob Size Audit

Estimated serialized JSON sizes for a **heavy user** profile (Milestone A, read-only audit — no migration performed).

## Assumptions

- **100 study sessions** (avg ~240 bytes/session JSON: `id`, `dateKey`, `minutes`, `subject`, `mode`, `timestampMs`, `questionsSolved`, `mistakeNotes` array).
- **500 PYQ attempts** stored in `stats_json` (`{"<qid>":{"a":N,"c":M}}`, avg ~32 bytes/entry).
- **200 mistake log entries** (avg ~320 bytes/entry: `id`, `dateKey`, `subject`, `note` up to ~120 chars, `timestampMs`, `isResolved`, `errorClass`, optional `photoPath`/`audioPath`/`pyqId`).
- **200 revision cards** (PYQ wrong cards + manual cards; avg ~450 bytes/card uncompressed, GZIP-compressed on disk by `RevisionDeckStore` where applicable).

## Estimated Sizes

| SharedPreferences Blob / Key | Store | Record Count | Avg Bytes/Record | Estimated Size | Status |
| --- | --- | ---: | ---: | ---: | --- |
| `sessions_json` | `StudyHistoryStore` | 100 | ~240 B | ~24 KB | OK |
| `mistakes_json` | `StudyHistoryStore` | 200 | ~320 B | ~64 KB | OK |
| `daily_minutes_json` | `StudyHistoryStore` | ~90 days | ~20 B | ~1.8 KB | OK |
| `stats_json` | `PyqBankStore` | 500 | ~32 B | ~16 KB | OK |
| Revision decks (`GZIP` + Base64 or file) | `RevisionDeckStore` | 200 cards | ~450 B raw (~140 B gz) | ~90 KB raw (~28 KB gz) | OK |
| **Combined total** | — | — | — | **~196 KB raw** (~134 KB gz) | OK |

## Threshold Check (> 500 KB Urgent Flag)

- **Urgent flags**: **None.** No individual SP blob exceeds 500 KB for the heavy-user profile above.
- **Growth risk to watch in Sprint 3**:
  - `mistakes_json` grows linearly if users accumulate >1,500 unresolved mistakes (~480 KB+).
  - Unbounded `sessions_json` grows linearly; at >2,000 sessions (~480 KB+) full SP deserialization on cold start will noticeably slow main-thread reads.
  - Note: Phase 1 `StorageMigrator` skips SP→Room backfill when a blob has >100 rows (documented in C5 reliability notes; fix deferred to Sprint 3).
