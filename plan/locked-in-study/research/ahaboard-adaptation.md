# AhaBoard (Public Product) — Clean-Room Adaptation for Locked-In Study

**Date:** 2026-12-17  
**Scope:** Product/UX/concept architecture analysis from public pages only (ahaboard.ai, Thetawave blog, App Store listing, GoodAI/TAAFT summaries).  
**Clean-room rule:** No branding, no proprietary copy/assets/source, no UI cloning. We extract mechanics and re-spec them in Locked-In Study language, visual system (Momentum UI / 3.0 direction), and offline-first/BYOK constraints.

## Sources reviewed (public)
- https://ahaboard.ai/ (home, AI homework helper, AI math tutor)
- https://thetawave.ai/blog/ahaboard-ai-guide (real lesson walkthrough; confirms mode/recap behavior)
- https://apps.apple.com/ai/app/ahaboard/id6827583525 (feature summary)
- https://goodai.life/tools/ahaboard and https://theresanaiforthat.com/ai/ahaboard/ (3rd-party summaries)

## Observed product mechanics (distilled)

### 1) Core lesson loop (input → teach → check → wrap-up)
- **Entry:** user asks by typing/voice, snaps homework/photo, or drops notes/PDF/slides/link/text.
- **Mode choice:** Topic / Exam Prep / Homework (public UI names).  
  - *Topic*: explain a concept visually until it clicks; can reframe on interruption.
  - *Exam Prep*: ingest study guide/notes; walk key points, flag common traps, target weak areas; ends with short quiz.
  - *Homework*: do not hand over final answer; one Socratic hint at a time; asks student to attempt next step and checks reasoning.
- **Teaching loop:** tutor finds where learner is stuck, explains aloud while drawing steps/graphs/diagrams; student can interrupt anytime ("cut in") and ask for another way; tutor adapts.
- **Wrap-up:** lesson ends with notes/recap + quick quiz (3 questions in marketing examples; recap quiz/flashcards shown in blog) + replay/step-through of lesson.

### 2) "Private teacher's notes" pre-pass
- Public claim (consistent across pages): before speaking, system writes **private teacher's notes** containing (a) worked solution, (b) likely mistakes, (c) teaching order.
- Effect: separates reasoning/planning from student-facing delivery; reduces arithmetic/logic drift, sequences explanation, anticipates traps. Graphs are "computed, not eyeballed" (supports correctness for visual math).
- Important limit stated publicly: mistakes still possible; user should verify important facts.

### 3) Interactive whiteboard & computed visuals
- Visuals are not decorative: each step is drawn (working, graph, diagram, force arrows, maps, side-by-side comparisons).
- Representations are **subject-form visuals** (plot intersections, free-body arrows, enzyme curves, Punnett grid, timeline/map) rendered as structured drawings, not LLM-guessed pixels.
- Interaction: interrupt/cut-in anytime; tutor tries another way without restarting lesson. This implies lesson state (plan + current step + board objects + dialogue) is preserved across turns.
- "Computed, not eyeballed" implies deterministic plotting/calculation for graphs/geometry; LLM supplies intent/parameters, renderer computes pixels.

### 4) End-of-lesson retention
- "Leave with notes + 3-question quiz + replay" maps to retrieval practice + feedback + spaced review.
- Blog shows: recap, 3 MCQs with instant feedback, 5 flashcards, replay lesson steps.
- Mechanic: convert the just-taught misconception into immediate check (quiz) and schedulable review (flashcards/mistake log).

## 1. Feature Breakdown Table

| Mechanic | Why it works | How we adapt it originally for Locked-In Study (clean-room) | Effort | Target Release |
|---|---|---|---|---|
| Mode-based lesson entry (Concept / Exam Drill / Homework Hint) | Matches intent; controls answer leakage & pacing | Add `TutorModeV2` in AI: **Concept** (explain), **Exam Drill** (PYQ/trap-first), **Homework Hint** (Socratic, no final answer until requested/earned). Reuse BYOK vault; no voice required v1. | S | R3 |
| Input from text + photo/PDF/notes | Reduces friction; meets student where stuck | Reuse existing AI Doubt text input; add "Attach photo/PDF" (image/PDF -> text/OCR/local parse) as optional. On-device ML Kit OCR first; Gemini vision only with explicit user consent (existing `generateStructuredJsonWithImage` path pattern). | M | R3 (text+image), Post-R5 (PDF/link ingestion) |
| 2-pass "teacher notes" pre-pass before visible teaching | Better step order, fewer hallucinated jumps, anticipates traps | `planPass` (private JSON: solution outline, common JEE/NEET traps, teaching steps, visual ops) then `teachStream`/step reveal using plan. Plan never shown raw by default; "Show plan" debug toggle for trust. | M | R3 |
| Structured step-by-step board (drawn steps) | Externalizes reasoning; lowers cognitive load | "Lesson Board" = vertical step cards + optional Canvas visual block per step. Steps are data (`LessonStep`) rendered natively (Compose), not model-drawn bitmaps. | M | R3 |
| Computed visuals (graphs/arrows/labels) via command schema | Deterministic, verifiable, low-token, re-playable offline | JSON `VisualOp` schema rendered by Compose Canvas (`LessonCanvas`). Model emits params only; app computes points (quadratic/line/projectile/sample tables). No "draw this pixel" prompts. | M-L | R3 (axes/plot/arrow/label), Post-R5 (geometry/diagram primitives) |
| Interrupt / "try another way" without losing state | Preserves agency; fixes confusion at point-of-failure | Each step has "I'm stuck" / "Show another way" / "Check my step". Sends current `LessonState` + selected step id + user doubt to BYOK; appends new step branch while keeping prior board. | M | R3 |
| Socratic homework gating | Prevents answer-dump cheating; builds transfer | Homework Hint mode: model returns `hint_level`, `question_to_student`, `next_step_prompt`; final answer hidden behind "Reveal after attempt" or after 2 hint cycles. Local policy enforced in UI. | S | R3 |
| End-of-lesson recap notes | Consolidates memory | Generate "Lesson Recap" card (concept, steps, formula/trap). Save as Notebook/Note snippet + local lesson JSON for replay. | S | R3 |
| 3-question quick check with instant feedback | Retrieval practice; surfaces misconception immediately | Generate 3 MCQ/short checks from plan+steps (1 concept, 1 trap, 1 application). Local grading; wrong answer shows corrective step link. | S | R3 |
| Mistake -> Mistake Log + Revision Deck (SM-2) | Closes loop into spaced repetition | On wrong quiz answer / flagged trap: one-tap "Add to Mistake Log" (existing `StudyHistoryStore`/`StudyMistakeLogPane`) and/or auto-create flashcard in `RevisionDeckStore` (existing SM-2). | S | R3 |
| Lesson replay (deterministic) | Review without re-paying tokens; works offline | Persist `LessonSession` JSON (inputs summary, plan, steps, visual ops, quiz, results). Replay renders from saved data; no network. | S | R3 |
| Exam-prep from user's notes/guide | Personalized to actual syllabus/test | v1: paste notes/text + select subject/chapter (PYQ bank context). v2: PDF/file import. PlanPass includes "key points + classic traps + weak-area quiz". | M | R3 (text/paste), Post-R5 (PDF/Drive import) |

## 2. Prompt & State Architecture Spec

### 2.1 Design goals
- BYOK-only; works with existing provider vault (`AiProvider` + `ByokVault` + `AiRestClient`).
- Offline-first: network only for generation; all generated artifacts saved locally and replayable.
- Low-cost: small structured JSON plans; bounded tokens; deterministic visuals computed locally.
- Safe: no secrets in prompts; no student PII; aggregate/study-context only; user controls what is sent.

### 2.2 Two-pass BYOK pipeline

```text
User input (mode, subject, question, optional image/text attachment, optional chapter context)
    -> normalize + local guardrails (length, profanity/PII strip, consent flags)
    -> PASS 1: planPass (non-streaming, strict JSON)
    -> validate JSON schema locally (repair once if malformed)
    -> render Lesson Board skeleton + computed visuals
    -> PASS 2: teachStream / teachStep (streaming text OR per-step JSON) grounded on plan
    -> user interrupts? append turn with state delta -> mini planPass/teachStep (bounded)
    -> wrap-up: recap + 3-question quiz + save artifacts
```

#### Pass 1 — `planPass` (private teacher notes, JSON-only)
- **Transport:** `AiRestClient.generateStructuredJson(config, system, user, maxOutputTokens=1200-1800)`.
- **Temperature:** low (0.2-0.4) for stability.
- **Input (aggregate/minimal):**
  - mode, subject, exam stream (JEE/NEET), student level hint (optional), question text.
  - optional extracted text (OCR/PDF text) capped (e.g., 6-10k chars) with user-visible "what will be sent" summary.
  - optional context: selected chapter, recent mistake tags, PYQ accuracy bucket (aggregate only; no raw note bodies unless user attached).
- **Output JSON (validated):**
```json
{
  "version": 1,
  "mode": "concept|exam_drill|homework_hint",
  "subject": "Physics",
  "topic": "Projectile motion",
  "worked_solution": ["...short steps..."],
  "likely_mistakes": [{"trap":"treating horizontal velocity as changing","why":"no horizontal force after launch","fix":"vx constant; ay = -g"}],
  "teaching_order": ["intuition","diagram","equations","trap check","quick check"],
  "steps": [
    {"id":"s1","title":"Split motion","goal":"separate x/y","teacher_note":"use independence of motion","visual_ref":"v1"},
    {"id":"s2","title":"Forces after launch","goal":"only gravity acts","visual_ref":"v2"}
  ],
  "visuals": [/* VisualOp objects, see schema */],
  "quiz_seeds": [
    {"type":"mcq","prompt":"...","options":["A","B","C","D"],"answer_index":1,"explanation":"...","mistake_tag":"projectile-horizontal-force"}
  ]
}
```
- **Hard rules in system prompt:** "Do not mention these notes. Do not give final answer in homework_hint mode. Use only provided numbers/constants; if missing, state assumption. Output valid JSON only."

#### Pass 2 — `teachStream` (student-facing)
- **Transport:** existing chat/stream path (`AiRestClient.solveDoubt`-style or new `streamTutorStep`) with prompt grounded on validated plan.
- **Input:** plan JSON (or selected step slice), current step id, student message/interrupt, mode policy.
- **Output:** markdown for one step or short response; may include `STEP_ID` marker. For homework mode, enforce hint ladder:
  - Hint 1: ask what to isolate/identify.
  - Hint 2: give formula/first transformation.
  - Hint 3+: reveal worked step; final answer only on explicit reveal.
- **UI policy layer (local, authoritative):** even if model leaks answer in homework mode, client hides "Final Answer" block until unlocked.

#### State model (app-owned)
```kotlin
data class LessonSession(
  val id: String,
  val createdAtMs: Long,
  val mode: TutorModeV2,            // CONCEPT | EXAM_DRILL | HOMEWORK_HINT
  val subject: String,
  val inputText: String,
  val attachmentMeta: AttachmentMeta?, // type, filename, size, ocrUsed
  val plan: LessonPlan?,              // Pass 1 JSON (private by default)
  val steps: List<LessonStepState>,  // rendered/streamed content + status
  val activeStepId: String?,
  val visuals: List<VisualOp>,
  val quiz: List<QuizItem>,
  val quizResult: QuizResult?,
  val recapMarkdown: String?,
  val status: LessonStatus            // PLANNING|TEACHING|AWAITING_ATTEMPT|WRAP_UP|SAVED|ERROR
)

data class LessonStepState(
  val id: String,
  val title: String,
  val goal: String,
  val visualRef: String?,
  val revealedText: String = "",
  val studentAttempt: String? = null,
  val hintLevel: Int = 0,
  val isComplete: Boolean = false
)
```
Persistence: `filesDir/ai-lessons/{sessionId}.json.gz` (atomic GZIP, same pattern as `RevisionDeckStore`). Index: small prefs/JSON list for recent lessons.

### 2.3 Lightweight JSON drawing-command schema (Compose Canvas)

Principle: model emits **semantic drawing commands**; renderer computes coordinates/pixels. Unknown ops ignored safely.

```json
{
  "id": "v1",
  "title": "Two balls at table edge",
  "width": 360,
  "height": 220,
  "padding": 16,
  "ops": [
    {"op":"axes","xMin":0,"xMax":10,"yMin":0,"yMax":6,"xLabel":"t (s)","yLabel":"height (m)","grid":true},
    {"op":"plot","expr":"y=5-0.5*9.8*x^2","xMin":0,"xMax":1.01,"samples":64,"style":"solid","label":"dropped"},
    {"op":"line","from":[0,5],"to":[8,5],"style":"dashed","label":"table level"},
    {"op":"arrow","from":[2,4],"to":[2,2.2],"label":"g"},
    {"op":"point","at":[1.0,0.1],"label":"lands"},
    {"op":"label","at":[6,5.4],"text":"same fall time"},
    {"op":"rect","from":[0,0],"to":[0.8,5],"style":"fill","label":"table"},
    {"op":"note","text":"vx constant; ay = -g"}
  ]
}
```

#### Kotlin model (proposed)
```kotlin
sealed interface VisualOp {
  data class Axes(val xMin: Float, val xMax: Float, val yMin: Float, val yMax: Float,
                  val xLabel: String = "", val yLabel: String = "", val grid: Boolean = true): VisualOp
  data class Plot(val expr: String, val xMin: Float, val xMax: Float, val samples: Int = 64,
                  val style: String = "solid", val label: String = ""): VisualOp // allowlisted expr only
  data class Line(val from: List<Float>, val to: List<Float>, val style: String = "solid", val label: String = ""): VisualOp
  data class Arrow(val from: List<Float>, val to: List<Float>, val label: String = ""): VisualOp
  data class Point(val at: List<Float>, val label: String = ""): VisualOp
  data class Label(val at: List<Float>, val text: String): VisualOp
  data class Rect(val from: List<Float>, val to: List<Float>, val style: String = "stroke", val label: String = ""): VisualOp
  data class Note(val text: String): VisualOp
}
```

#### Renderer rules
- Pure Compose Canvas; no WebView, no JS, no network.
- Coordinate transform: math space (`Axes`) -> canvas space; if no axes, use normalized 0..100 virtual coords.
- Plot evaluator: **allowlisted parser only** (numbers, x, + - * / ^, parentheses, sin/cos/tan/sqrt/abs/exp/log, pi, e). No arbitrary code eval.
- Clamp samples (<=128), clamp ranges, reject NaN/inf points; fail-soft per op.
- Draw order: axes/grid -> fills -> lines/plots -> arrows/points -> labels/notes.
- Accessibility: contentDescription = title + note + key labels; text also shown below canvas.
- Performance: cache computed plot points by (expr, range, samples); keep canvas <= 1 per visible step.

## 3. Offline & Low-Cost Constraints

### Works offline (no key/network)
- Replay saved lesson sessions (`ai-lessons/*.json.gz`) including steps, visuals, recap, quiz.
- Re-render all `VisualOp` canvases locally (deterministic).
- Review saved quiz results and recap notes.
- Add wrong answers to Mistake Log / Revision Deck; review due cards via existing SM-2 (`RevisionDeckStore` / `ReviewScheduler`).
- Rule-based/local fallback: show "offline tutor template" (question, known formula sheet link area, user-written steps) and allow manual "mark understood / add to mistakes".
- Local plotting utility (manual): student enters function/range -> Canvas renders (no AI).

### Degrades cleanly without API key / weak device (Vivo Y33s-class)
- No key: hide generation actions except disabled CTA "Add BYOK key to generate lesson"; replay/review remain fully usable.
- No network: detect before call (`AiOfflinePolicy` / connectivity check), show explicit offline state, never hang spinner.
- Weak device/low RAM:
  - one active lesson in memory; lazy-render step cards.
  - cap attachments (image compress <= 1280px, PDF text cap, max 1 image/turn).
  - cap plan tokens/steps (max 5 steps, 3 visuals, 3 quiz items).
  - no background streaming while app backgrounded; persist partial session on pause.
  - avoid big bitmaps in board state; store image URI/hash, not raw bytes in JSON.
- Low-cost BYOK:
  - default to cheap/flash model (`defaultModel` already per provider); single plan call + 1 teach call per lesson typical.
  - "Regenerate step" only on demand; cache/reuse plan for follow-ups.
  - send extracted text summary, not whole PDF; send aggregate context only.
- Failure modes: malformed JSON -> 1 repair attempt -> fallback to plain `solveDoubt` text answer (existing path) with note "Structured lesson unavailable; showing plain tutor answer".

## 4. Exact Implementation Roadmap (repo-specific)

### Extend (existing files)
| File | Change |
|---|---|
| `android-twa/.../nativeui/ai/AiRestClient.kt` | Add `planLesson(...)` / `teachLessonStep(...)` prompts; reuse `generateStructuredJson()` and existing Gemini/OpenAI-compatible calls. Add strict JSON repair retry helper (1 retry). Keep `solveDoubt()` intact as fallback. |
| `android-twa/.../nativeui/ai/ByokVault.kt` | No schema change required; optionally store per-feature model override later (not needed v1). Reuse as-is. |
| `android-twa/.../nativeui/ai/AiOfflinePolicy.kt` | Reuse for preflight "can call AI" and user-facing offline copy. |
| `android-twa/.../nativeui/ui/ai/StudyCoach.kt` | Reuse aggregate-context pattern (`collectInput`/`buildAggregatePrompt`) for exam-drill personalization; add optional "Generate lesson from weak area" action (launches Lesson mode, no new AI path inside coach). |
| `android-twa/.../nativeui/ui/ai/StudyMistakeLogPane.kt` | Add "Practice this as lesson" / "Add to revision deck" deep-link hooks; reuse existing media/flagging UI. |
| `android-twa/.../nativeui/ui/ai/AiDoubtScreen.kt` | Add entry point/tab chip for `Lesson` (or "Guided Lesson") alongside existing doubt/tutor UI. Keep existing doubt flow default and unchanged. |
| `android-twa/.../nativeui/data/RevisionDeckStore.kt` | Reuse `syncMistakeRevisionDeck()` / `createFlashcardsFromNotebookElements()` patterns; add `createDeckFromLessonQuiz(...)` (new function) for 3-question wrap-up cards. |
| `android-twa/.../nativeui/data/ReviewScheduler.kt` | Reuse as-is (SM-2). No behavior change. |
| `android-twa/.../nativeui/data/StudyHistoryStore.kt` | Reuse mistake save APIs for wrong-quiz/trap capture; add minimal lesson-history index only if needed. |
| `android-twa/.../nativeui/ui/calendar/CalendarScreen.kt` / `home/LandscapeDashboard.kt` | Optional later: surface "Resume lesson / due lesson quiz" card. Not required for R3 MVP. |

### Add (new, small, focused)
| File | Purpose |
|---|---|
| `android-twa/.../nativeui/ai/LessonModels.kt` | `LessonSession`, `LessonPlan`, `LessonStepState`, `VisualOp`, `QuizItem`, enums. Kotlinx/JSON-serializable simple data classes. |
| `android-twa/.../nativeui/ai/LessonPrompts.kt` | Clean-room system/user prompt builders for `planPass` and `teachStep` (mode-specific rules, JEE/NEET guardrails). |
| `android-twa/.../nativeui/ai/LessonRepository.kt` | Orchestrates planPass -> validate -> teachStep -> wrap-up; handles repair/fallback; no UI. |
| `android-twa/.../nativeui/data/LessonSessionStore.kt` | Atomic GZIP save/load/list/delete for lesson sessions (same pattern as `RevisionDeckStore`). |
| `android-twa/.../nativeui/ui/ai/LessonScreen.kt` | Compose UI: mode picker, input, step board, interrupt box, quiz, recap/replay. Uses Momentum UI components. |
| `android-twa/.../nativeui/ui/ai/LessonCanvas.kt` | Deterministic Compose Canvas renderer for `VisualOp` schema + allowlisted expression plotter. |
| `android-twa/.../nativeui/ui/ai/LessonViewModel.kt` (or lightweight state holder) | UI state, cancellation, persistence, offline gating. |

### Keep untouched
- `RevisionDeckStore` SM-2 math / `ReviewScheduler` behavior (reuse only).
- `PresenceAuth`, Firebase sync, leaderboard, rooms, focus core, PYQ bank data formats.
- Existing `solveDoubt()` request/response contract (kept as fallback).
- Web landing page (`src/`), build pipeline, unrelated modules.
- No new themes; follow existing/Momentum 3.0 direction.

### Suggested rollout (effort-shaped)
1. **R3 MVP (S/M):** text-only Concept/Homework Hint/Exam Drill, `planPass` + per-step teach, step cards, 3-question quiz, recap save/replay, mistake/deck handoff. No canvas except simple formatted math/Markdown.
2. **R3.1 (M):** `LessonCanvas` with Axes/Plot/Line/Arrow/Point/Label/Note + allowlisted plot evaluator; attach photo OCR consent path.
3. **Post-R5 (L):** PDF/notes ingestion, richer diagram primitives (free-body presets, geometry), voice-in, bilingual toggle, cross-device lesson sync (metadata only if zero-cost).

## Validation / acceptance criteria (for implementation)
- Unit tests: plan JSON parse/repair, VisualOp parser/evaluator (allowlist + NaN clamps), homework-mode answer gating, lesson store round-trip, quiz->mistake/deck mapping.
- Manual: airplane mode replay works; no-key state is explicit; interrupt preserves prior steps; wrong quiz answer creates Mistake Log entry; Vivo Y33s-class scroll/render smooth (no large bitmaps).
- Cost guard: log token/char counts in debug build; cap prompt/attachment sizes.

## Non-goals (now)
- No live voice tutor, no TTS/STT requirement.
- No pixel/SVG generation by LLM.
- No auto-grading of handwritten full solutions from raw pixels.
- No cloud lesson backend; no new paid services. 
