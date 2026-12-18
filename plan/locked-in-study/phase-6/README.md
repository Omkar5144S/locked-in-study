# Phase 6 — R2 Mastery Loop (v2.7.0)

Release R2 scope: Mastery Loop + Deterministic Guided Lesson Whiteboard + R1 Polish.
Spec: `plan/locked-in-study/research/lesson-canvas-spec.md`.
Version: `2.7.0` / `versionCode 264`.

## Implemented in this phase

- R1 quick polish: FocusViewModel Today refresh on prefs/session changes; LockedInNavBar Capture FAB clearance at 360dp; `MomentumMotion` skeleton shimmer/stagger wiring.
- Deterministic whiteboard (`LessonModels`, `SafePlotExpression`, `LessonStateMachine`, `LessonSessionStore`, `LessonCanvas`, `LessonRepository`, `LessonPrompts`, `MiniJson`): strict bounded drawing schema, allowlisted plot evaluator, 2-pass Guided Lesson (`planPass` → `teachStep`) with `Concept | Exam Drill | Homework Hint` modes, interrupt/branch preservation, atomic `filesDir/ai-lessons/*.json.gz` persistence.
- Mastery Loop: universal Capture hub (OCR/paste/type, review, Explain, practice Qs, flashcards, Mistake Log/Notes), Notes Study Lens (selection actions, backlinks, source metadata), Feynman Mode, Doubt → Deck, diagnostic error tags, Lecture Digest, Review hub.
- Pure-JVM tests for evaluator, schema bounds, state machine, session store, schemas, mission integration.

## Verification

- `npm test` (32 pass baseline; re-run after release)
- `npm run build`
- `cd android-twa && ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --console=plain -q` (needs `JAVA_HOME` = JDK 17; default `java` is 25 and Gradle 8.11 fails with "Type T not present")
- Device checks: iQOO 15 / Vivo Y33s (see ROADMAP; not claimed here).

Note: this directory is intentionally untracked; do not commit `plan/` unless explicitly requested.
