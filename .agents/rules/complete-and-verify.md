---
trigger: always_on
---

# Complete and Verify Rules

1. **Zero Midway Truncation**:
   - Budget output density across all requested sections so multi-part blueprints, code edits, and implementations complete cleanly in one response without cutting off or leaving placeholders (`// TODO`, `...`).

2. **Zero-Cost & Offline-First Invariants**:
   - Keep core study, focus, notes, revision, and CBT features 100% offline with `$0` backend cost.
   - Preserve `com.google.mlkit.vision.digitalink.recognition.*` imports in `NotesStorage.kt` for ML Kit Digital Ink `19.0.0` compatibility.
   - Use atomic `.tmp` + `.bak` writes (with `fd.sync()`) for `.json.gz` storage files (`NotesStorage.kt`, `RevisionDeckStore.kt`, `StudyHistoryStore.kt`).

3. **120Hz & Adaptive Breakpoints**:
   - Defer continuous animations (scroll offsets, progress rings, liquid pill scrub, canvas zoom/pan, press-resistance scale) to GPU Draw/Layout phases via `Modifier.graphicsLayer { ... }` and lambda `Modifier.offset { ... }`.
   - Keep a maximum of 3 right-hand action icons in `LockedInTopBar`.
   - Use adaptive window-width breakpoints (`360dp` compact, `412dp` standard phone, `720dp+` Study-Deck multi-pane) rather than `Configuration.ORIENTATION_LANDSCAPE` alone so split-screen windows stay crisp.
