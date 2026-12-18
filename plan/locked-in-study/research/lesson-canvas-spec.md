# LessonCanvas Spec — Audit + Deterministic Renderer Contract

**Date:** 2026-12-17  
**Status:** Research/spec only. No app code changed.  
**Scope:** Existing AI whiteboard/visual rendering in `android-twa/` + strict schema/prompts/skeleton for a deterministic `LessonCanvas`.

## 1) Current whiteboard / AI drawing code (located)

| Area | File | Role |
|---|---|---|
| AI companion "Whiteboard" tab (dynamic lesson visual) | `android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/ai/companion/AiCompanionDrawer.kt` | Generates/parses AI whiteboard deck; renders `WhiteboardDiagramCanvas`; step state, hint/reveal, mind-map streaming. |
| AI whiteboard data model + parser + prompts | `android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/ai/companion/AiCompanionModels.kt` | `WhiteboardDiagramKind/WhiteboardStep/WhiteboardDeck`, `SocraticWhiteboardEngine` (validate nodes, evaluate attempts, parse dynamic JSON), `AiCompanionDynamicPrompts.whiteboardPrompt/roadmapPrompt`, `SimpleJsonParser`. |
| Formula renderer (AI text math/chem) | `android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/math/FormulaCanvas.kt` | Compose Canvas formula layout/draw (`FormulaRenderer.draw`, `FormulaCanvas`). |
| Formula parser | `android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/math/FormulaParser.kt` | Parses LaTeX/`\ce{}` into `FormulaNode`; splits text/formula segments. |
| AI doubt screen (uses formula renderer) | `android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/ai/AiDoubtScreen.kt` | Renders AI answers; imports `FormulaCanvas`/`FormulaParser` (`:116-118`), BYOK gate/retry UI. |
| Rooms collaborative whiteboard (user strokes, not AI visuals) | `android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WhiteboardModel.kt` | Normalized stroke model (`NormalizedPoint` 0..1), tools/grid/zoom/pan, math solve helper. No AI-generated drawing op renderer. |
| BYOK + AI transport + offline policy (reuse) | `android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ai/ByokVault.kt`, `AiRestClient.kt`, `AiOfflinePolicy.kt` | Key/model storage, Gemini/OpenAI-compatible calls, JSON generation, SSE stream, offline sentinel (`httpCode==0`). |

No `LessonCanvas.kt`, no SVG AI renderer, no arbitrary AI drawing-code executor found.

## 2) Root-cause audit (why AI-generated visuals break)

### A. Dynamic AI "whiteboard" is template-picked, not data-driven drawing
- `AiCompanionModels.kt:215-247` defines only 4 enum kinds (`INCLINE, SPHERE, GRAPH, CAUSE_EFFECT`) + text nodes/edges/formula/callout. No primitive drawing ops, no coordinates, no axis/range/plot data.
- `AiCompanionModels.kt:805-930` (`parseDynamicWhiteboardJson`) accepts model JSON but coerces visuals to fixed kinds by index: `kinds = [CAUSE_EFFECT, GRAPH, CAUSE_EFFECT]` (`:820-824`) then `diagramKind = kinds[idx % kinds.size]` (`:891`). Model cannot control actual geometry.
- `AiCompanionModels.kt:836-855` extracts node labels only; ignores node ids/positions and drops edges from rendering semantics. Edges are parsed (`:842-848`) and stored (`:900`) but never drawn.
- `AiCompanionModels.kt:274-286` (`validateDiagramNodes`) pads/truncates to exactly 3 labels with subject fallback. This prevents empty boxes but also hides missing/extra structure.

**Effect:** AI can "sound right" in text while visual is wrong template; edges/relations not represented; >3 concepts collapse.

### B. Renderer draws hardcoded pixels, not lesson data
- `AiCompanionDrawer.kt:1118-1235` (`WhiteboardDiagramCanvas`) hardcodes 4 drawings with fixed fractional coordinates (`w*0.56f`, `h*0.42f`, etc.). Only node labels vary.
- `AiCompanionDrawer.kt:1123-1175` CAUSE_EFFECT renders 3 fixed boxes + 2 fixed arrows regardless of edge meaning.
- `AiCompanionDrawer.kt:1177-1209` INCLINE/SPHERE/GRAPH are static diagrams (same ramp/sphere/curve) for any lesson.
- `AiCompanionDrawer.kt:1211-1233` bottom labels are fixed row, `maxLines=1`, `weight(1f)`, `TextOverflow.Ellipsis`; long labels clip/overlap visually on small width.

**Effect:** wrong diagram for topic, label overflow, no deterministic mapping from model data to geometry.

### C. Prompt/schema mismatch and weak validation
- `AiCompanionModels.kt:1161-1183` prompt asks for `nodes/edges/keyFormulaOrPathway/examTrap/recallQuestion...` but no bounded drawing schema, no numeric ranges, no coordinate system, no max-op/max-visual limits.
- `AiCompanionModels.kt:1185-1255` uses hand-rolled `SimpleJsonParser` (good: no Android JSON dependency in tests), but parseDynamicWhiteboardJson silently drops invalid steps/nodes (`return@forEachIndexed`) and accepts loose shapes.
- `AiRestClient.kt:169-217` enforces JSON MIME only for Gemini (`responseMimeType = "application/json"`). OpenAI-compatible providers use plain chat completions with no JSON-schema/JSON-mode guarantee -> malformed/non-JSON output risk.
- `AiCompanionDrawer.kt:386-393` on parse failure sets generic `Request failed.` / keeps old deck; user sees no visual or stale visual.

**Effect:** parse failures, stale/wrong visuals, provider-dependent breakage.

### D. State/replay gaps (not crashy, but causes "lost" visuals)
- `AiCompanionDrawer.kt:184-235` keeps deck/steps in `remember(video.id, deck?.id)` only; no lesson-session state model for AI-drawn canvas ops.
- `AiCompanionDrawer.kt:175-205,368-369` caches raw JSON in `AiArtifactCache`/prefs, but replay is "reparse JSON into same limited template", not deterministic visual-op replay.
- No `filesDir/ai-lessons/*.json.gz` lesson session store exists for this flow.

**Effect:** cannot reliably replay/restore exact generated visual sequence; future interrupt/branch would risk wiping transient UI state if not modeled.

### E. Formula/mind-map rendering limits (adjacent, not the lesson board)
- `FormulaParser.kt:58-205` parses bounded LaTeX subset; unsupported commands degrade to literal text/symbol fallback. `FormulaCanvas.kt:49-175` draws parsed nodes; complex/long formulas can be horizontally dense (scroll container exists at `:280-309`) but not semantic graph/diagram rendering.
- `AiDoubtScreen.kt:116-118` uses FormulaCanvas for AI text segments only; this is not a geometric whiteboard.
- Rooms whiteboard (`WhiteboardModel.kt`) is normalized-stroke ink (`0..1` points), user-authored; safe model but irrelevant to AI-generated lesson diagrams.

### Confirmed non-causes / constraints
- No JS engine/eval/SVG runtime for AI visuals. No reflection-based drawing.
- Current AI diagram canvas is stateless Compose `Canvas` (no mutable path state loss on recomposition by itself).

## 3) Strict JSON drawing schema (deterministic, bounded)

### Hard bounds (validator MUST enforce)
```kotlin
object LessonCanvasBounds {
    const val MAX_STEPS = 5
    const val MAX_VISUALS_PER_LESSON = 3
    const val MAX_OPS_PER_VISUAL = 20
    const val MAX_LABEL_CHARS = 48
    const val MAX_NOTE_CHARS = 120
    const val MAX_PLOT_SAMPLES = 96
    const val MAX_ABS_COORD = 1000f
    const val MIN_ABS_COORD = -1000f
    const val MAX_PLOTS_PER_VISUAL = 2
}
```

Validation rule: clamp numeric coords to `[-1000,1000]`; discard NaN/Inf; discard unknown op; discard visual if it has 0 valid ops; discard lesson visuals beyond 3; discard steps beyond 5. Never throw.

### Kotlin models (`@Serializable` shape; org.json equivalent)
```kotlin
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LessonVisual(
    val id: String,                       // "v1"
    val title: String = "",
    val width: Int = 360,                 // logical units, informational
    val height: Int = 220,
    val ops: List<VisualOp> = emptyList() // validated <= 20
)

@Serializable
sealed interface VisualOp

@Serializable @SerialName("axes")
data class AxesOp(
    val xMin: Float, val xMax: Float,
    val yMin: Float, val yMax: Float,
    val xLabel: String = "",
    val yLabel: String = "",
    val grid: Boolean = true
) : VisualOp

@Serializable @SerialName("plot")
data class PlotOp(
    val expr: String,                     // allowlisted expression in x
    val xMin: Float? = null,              // default: axes.xMin
    val xMax: Float? = null,              // default: axes.xMax
    val samples: Int = 64,                // clamped 16..96
    val label: String = "",
    val style: String = "solid"           // solid|dashed
) : VisualOp

@Serializable @SerialName("line")
data class LineOp(
    val x1: Float, val y1: Float,
    val x2: Float, val y2: Float,
    val label: String = "",
    val style: String = "solid",          // solid|dashed
    val arrow: Boolean = false            // true => arrow head at end
) : VisualOp

@Serializable @SerialName("arrow")
data class ArrowOp(
    val x1: Float, val y1: Float,
    val x2: Float, val y2: Float,
    val label: String = ""
) : VisualOp

@Serializable @SerialName("point")
data class PointOp(
    val x: Float, val y: Float,
    val label: String = ""
) : VisualOp

@Serializable @SerialName("label")
data class LabelOp(
    val x: Float, val y: Float,
    val text: String,
    val align: String = "start"           // start|center|end
) : VisualOp
```

`org.json` parse rule: read `op` string; switch on allowlist (`axes`,`plot`,`line`,`arrow`,`point`,`label`); unknown -> skip. Coerce numbers with `optDouble` and reject non-finite.

### Example visual payload
```json
{
  "id":"v1",
  "title":"Projectile: same fall time",
  "width":360,"height":220,
  "ops":[
    {"op":"axes","xMin":0,"xMax":4,"yMin":0,"yMax":6,"xLabel":"x (m)","yLabel":"y (m)","grid":true},
    {"op":"line","x1":0,"y1":5,"x2":4,"y2":5,"style":"dashed","label":"table"},
    {"op":"plot","expr":"5-4.9*x^2","xMin":0,"xMax":1.01,"samples":64,"label":"dropped"},
    {"op":"arrow","x1":2,"y1":4,"x2":2,"y2":2.2,"label":"g"},
    {"op":"point","x":1.01,"y":0,"label":"lands"},
    {"op":"label","x":2.2,"y":5.4,"text":"same t, different x"}
  ]
}
```

### Plot expression evaluator spec (safe)

No `eval`, no JS engine, no reflection, no scripting. Parse with a tiny recursive-descent / shunting-yard parser over an allowlist.

Allowed:
- variable: `x` (or `t` alias normalized to x)
- literals: decimal numbers, `pi`, `e`
- unary: `+ -`
- binary: `+ - * / ^`
- functions (1 arg): `sin cos tan sqrt abs ln log exp`
- parentheses: `( ... )`

Rejected:
- any other identifier (`y`, `sinx` typo, `import`, `Math`, `__`), commas, semicolons, assignments, property access, whitespace-only tricks beyond normal spacing.
- expression length > 64 chars.
- token count > 48.
- nesting depth > 12.
- samples > 96 or < 16.
- more than 2 plots per visual.

Runtime safety:
```text
for each sample i in [0..n-1]:
  x = lerp(xMin, xMax, i/(n-1))
  y = eval(expr, x)
  if !isFinite(y): skip point (break segment)
  clamp y to [-MAX_ABS_COORD, MAX_ABS_COORD] for drawing bounds only
  if |y| > 1e6: skip point
render as polyline segments; gaps on invalid points (no crash)
```

Power rule: `a^b` allowed only when `abs(b) <= 6` or `b` is integer-like within epsilon; else skip point. `sqrt(x)` for `x<0`, `ln/log(x<=0)`, division by zero -> skip point.

## 4) `planPass` and `teachStep` prompt templates

Use with `AiRestClient.generateStructuredJson(...)`. Gemini gets JSON MIME; for other providers keep "JSON only" + 1 repair retry.

### `planPass` (private, JSON only)
```text
SYSTEM:
You are LOCKED-IN Lesson Planner for JEE/NEET students.
Return ONLY valid JSON. No markdown, no prose outside JSON.
Do not mention these notes to the student.
Follow bounds exactly:
- max 5 steps
- max 3 visuals total
- max 20 ops per visual
- allowed visual ops only: axes, plot, line, arrow, point, label
- plot expr uses only x, numbers, pi, e, + - * / ^ ( ) and sin cos tan sqrt abs ln log exp
- coordinates/ranges must be finite and within [-1000,1000]
- homework_hint mode must not reveal final answer in teaching_text fields
If uncertain, make a safe assumption and state it in assumptions[].

USER:
{
  "task":"planPass",
  "mode":"concept|exam_drill|homework_hint",
  "subject":"Physics|Chemistry|Maths|...",
  "stream":"JEE|NEET",
  "question":"<student question>",
  "student_context":{"weak_topics":[],"recent_mistake_tags":[],"level":"class 11|12|dropper|unknown"},
  "constraints":{"max_steps":5,"max_visuals":3,"max_ops_per_visual":20}
}

REQUIRED JSON:
{
  "schemaVersion":1,
  "mode":"concept",
  "subject":"Physics",
  "topic":"...",
  "assumptions":[],
  "worked_solution":["..."],
  "likely_mistakes":[{"trap":"...","why":"...","fix":"..."}],
  "teaching_order":["..."],
  "steps":[
    {"id":"s1","title":"...","goal":"...","visual_id":"v1","teacher_note_private":"...","student_prompt":"...","reveal_policy":"normal|hint_only"}
  ],
  "visuals":[
    {"id":"v1","title":"...","width":360,"height":220,"ops":[{"op":"axes","xMin":0,"xMax":10,"yMin":0,"yMax":6,"xLabel":"x","yLabel":"y","grid":true}]}
  ],
  "quiz_seeds":[
    {"id":"q1","type":"mcq","prompt":"...","options":["A","B","C","D"],"answer_index":0,"explanation":"...","mistake_tag":"...","step_id":"s1"}
  ]
}
```

### `teachStep` (student-facing, grounded)
```text
SYSTEM:
You are LOCKED-IN Tutor. Teach ONE step only, grounded on plan JSON.
Never mention private teacher notes.
Never invent new visuals or coordinates. Use only visual_id from plan.
Mode rules:
- concept: explain clearly, show reasoning.
- exam_drill: focus on trap + fast check.
- homework_hint: Socratic only. Do NOT give final answer. Ask student to attempt next step.
Return ONLY valid JSON.

USER:
{
  "task":"teachStep",
  "mode":"concept|exam_drill|homework_hint",
  "plan": <validated planPass JSON>,
  "lesson_state":{
    "session_id":"...",
    "active_step_id":"s2",
    "completed_step_ids":["s1"],
    "student_attempt":"...",
    "interrupt":"",            // "I'm stuck" / "try another way" / "check my step"
    "hint_level":0,
    "board_locked":true
  }
}

REQUIRED JSON:
{
  "schemaVersion":1,
  "step_id":"s2",
  "status":"teach|awaiting_attempt|branch|complete",
  "student_text":"...",          // markdown allowed inside this string only
  "hint_level":0,
  "reveal_final_answer":false,   // must be false in homework_hint unless policy allows
  "visual_id":"v1",
  "next_step_id":"s3",
  "branch":{
    "created":false,
    "from_step_id":"s2",
    "new_step":{"id":"s2b","title":"Another way","goal":"...","visual_id":"v1","student_prompt":"..."}
  }
}
```

Interrupt/branch rule: when `interrupt` present, keep existing `steps` and `visuals` immutable; append at most 1 branch step (`s{n}b`) and set `next_step_id` to it. No canvas reset.

## 5) Minimal `LessonCanvas.kt` proposal (Compose skeleton)

Path (proposed): `android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/ai/LessonCanvas.kt`

```kotlin
package app.omkar.lockedin.nativeui.ui.ai

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.File
import java.util.zip.GZIPInputStream
import kotlin.math.*

// Reuse existing app AI infra: ByokVault/AiRestClient/AiOfflinePolicy in LessonRepository (not in canvas).

data class Viewport(val xMin: Float, val xMax: Float, val yMin: Float, val yMax: Float)

private fun safeViewport(ops: List<VisualOp>): Viewport {
    val axes = ops.filterIsInstance<AxesOp>().firstOrNull()
    if (axes != null) {
        val x0 = axes.xMin.coerceIn(-1000f, 1000f); val x1 = axes.xMax.coerceIn(-1000f, 1000f)
        val y0 = axes.yMin.coerceIn(-1000f, 1000f); val y1 = axes.yMax.coerceIn(-1000f, 1000f)
        return Viewport(minOf(x0,x1), maxOf(x0,x1).let { if (it == minOf(x0,x1)) it+1f else it },
                        minOf(y0,y1), maxOf(y0,y1).let { if (it == minOf(y0,y1)) it+1f else it })
    }
    // fallback: infer from points/lines/arrows/labels, else 0..10
    val xs = mutableListOf<Float>(); val ys = mutableListOf<Float>()
    ops.forEach { op -> when (op) {
        is PointOp -> { xs += op.x; ys += op.y }
        is LabelOp -> { xs += op.x; ys += op.y }
        is LineOp -> { xs += op.x1; xs += op.x2; ys += op.y1; ys += op.y2 }
        is ArrowOp -> { xs += op.x1; xs += op.x2; ys += op.y1; ys += op.y2 }
        else -> Unit
    } }
    if (xs.isEmpty()) return Viewport(0f,10f,0f,10f)
    val padX = ((xs.max()-xs.min()).takeIf { it > 0f } ?: 2f) * 0.15f
    val padY = ((ys.max()-ys.min()).takeIf { it > 0f } ?: 2f) * 0.15f
    return Viewport(xs.min()-padX, xs.max()+padX, ys.min()-padY, ys.max()+padY)
}

private data class Mapper(val vp: Viewport, val left: Float, val top: Float, val w: Float, val h: Float) {
    fun x(x: Float): Float = left + ((x - vp.xMin) / (vp.xMax - vp.xMin).coerceAtLeast(1e-6f)) * w
    fun y(y: Float): Float = top + h - ((y - vp.yMin) / (vp.yMax - vp.yMin).coerceAtLeast(1e-6f)) * h // y up
    fun pt(x: Float, y: Float) = Offset(this.x(x), this.y(y))
}

@Composable
fun LessonCanvas(
    visual: LessonVisual,
    modifier: Modifier = Modifier,
    maxHeightDp: Int = 220
) {
    val validOps = remember(visual.id, visual.ops) {
        visual.ops.take(LessonCanvasBounds.MAX_OPS_PER_VISUAL).filter { it.isFiniteAndSafe() }
    }
    val viewport = remember(visual.id, validOps) { safeViewport(validOps) }
    val textMeasurer = rememberTextMeasurer()
    val colors = LessonCanvasColors.fromMaterial(MaterialTheme.colorScheme)

    Column(modifier.background(colors.surface, RoundedCornerShape(12.dp)).padding(8.dp)) {
        if (visual.title.isNotBlank()) {
            Text(visual.title, style = MaterialTheme.typography.labelMedium, color = colors.text,
                 maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
        }
        Canvas(Modifier.fillMaxWidth().height(maxHeightDp.dp)) {
            val pad = 28.dp.toPx()
            val m = Mapper(viewport, pad, pad/2f, (size.width - pad*1.4f).coerceAtLeast(1f),
                           (size.height - pad*1.2f).coerceAtLeast(1f))
            drawRect(colors.plotBg, size = size)
            validOps.forEach { op -> drawOp(op, m, colors, textMeasurer) } // unknowns already filtered
        }
        val note = validOps.filterIsInstance<LabelOp>().take(2).joinToString(" · ") { it.text }
        if (note.isBlank()) {
            // optional: show axis labels / legend text for a11y
        }
    }
}

private fun DrawScope.drawOp(op: VisualOp, m: Mapper, c: LessonCanvasColors, tm: TextMeasurer) {
    when (op) {
        is AxesOp -> drawAxes(op, m, c, tm)
        is PlotOp -> drawPlot(op, m, c)
        is LineOp -> drawLineOrArrow(op.x1, op.y1, op.x2, op.y2, op.label, op.style, op.arrow, m, c, tm)
        is ArrowOp -> drawLineOrArrow(op.x1, op.y1, op.x2, op.y2, op.label, "solid", true, m, c, tm)
        is PointOp -> {
            val p = m.pt(op.x, op.y)
            drawCircle(c.accent, radius = 4.dp.toPx(), center = p)
            if (op.label.isNotBlank()) drawLabel(op.label, p + Offset(6f,-10f), c, tm)
        }
        is LabelOp -> drawLabel(op.text.take(48), m.pt(op.x, op.y), c, tm, op.align)
    }
}

private fun DrawScope.drawAxes(op: AxesOp, m: Mapper, c: LessonCanvasColors, tm: TextMeasurer) {
    val x0 = m.x(m.vp.xMin); val x1 = m.x(m.vp.xMax); val y0 = m.y(m.vp.yMin); val y1 = m.y(m.vp.yMax)
    if (op.grid) {
        for (i in 0..4) {
            val gx = x0 + (x1-x0)*i/4f; val gy = y1 + (y0-y1)*i/4f
            drawLine(c.grid, Offset(gx,y1), Offset(gx,y0), strokeWidth = 1f)
            drawLine(c.grid, Offset(x0,gy), Offset(x1,gy), strokeWidth = 1f)
        }
    }
    val axisY = m.y(if (0f in m.vp.yMin..m.vp.yMax) 0f else m.vp.yMin)
    val axisX = m.x(if (0f in m.vp.xMin..m.vp.xMax) 0f else m.vp.xMin)
    drawLine(c.axis, Offset(x0, axisY), Offset(x1, axisY), strokeWidth = 2f)
    drawLine(c.axis, Offset(axisX, y0), Offset(axisX, y1), strokeWidth = 2f)
    if (op.xLabel.isNotBlank()) drawLabel(op.xLabel, Offset(x1-24f, axisY+6f), c, tm)
    if (op.yLabel.isNotBlank()) drawLabel(op.yLabel, Offset(axisX+6f, y1-2f), c, tm)
}

private fun DrawScope.drawPlot(op: PlotOp, m: Mapper, c: LessonCanvasColors) {
    val expr = SafePlotExpression.compile(op.expr) ?: return // invalid => skip
    val xMin = (op.xMin ?: m.vp.xMin); val xMax = (op.xMax ?: m.vp.xMax)
    if (!xMin.isFinite() || !xMax.isFinite() || xMax <= xMin) return
    val n = op.samples.coerceIn(16, 96)
    val path = Path(); var started = false
    for (i in 0..n) {
        val x = xMin + (xMax-xMin) * i / n
        val y = expr.eval(x) ?: run { started = false; continue } // gap on invalid
        val p = m.pt(x, y.coerceIn(-1000f,1000f))
        if (!p.x.isFinite() || !p.y.isFinite()) { started = false; continue }
        if (!started) { path.moveTo(p.x, p.y); started = true } else path.lineTo(p.x, p.y)
    }
    val effect = if (op.style == "dashed") PathEffect.dashPathEffect(floatArrayOf(10f,8f)) else null
    drawPath(path, c.primary, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, pathEffect = effect))
}

private fun DrawScope.drawLineOrArrow(
    x1:Float,y1:Float,x2:Float,y2:Float,label:String,style:String,arrow:Boolean,
    m: Mapper, c: LessonCanvasColors, tm: TextMeasurer
) {
    val a = m.pt(x1,y1); val b = m.pt(x2,y2)
    val effect = if (style=="dashed") PathEffect.dashPathEffect(floatArrayOf(10f,8f)) else null
    drawLine(c.secondary, a, b, strokeWidth = 2.dp.toPx(), pathEffect = effect)
    if (arrow) drawArrowHead(a,b,c.secondary)
    if (label.isNotBlank()) drawLabel(label, Offset((a.x+b.x)/2f + 4f, (a.y+b.y)/2f - 10f), c, tm)
}

private fun DrawScope.drawArrowHead(from: Offset, to: Offset, color: Color) {
    val angle = atan2((to.y-from.y).toDouble(), (to.x-from.x).toDouble())
    val len = 10.dp.toPx()
    for (sign in listOf(1,-1)) {
        val a = angle + sign * 2.6
        drawLine(color, to, Offset((to.x-len*cos(a)).toFloat(), (to.y-len*sin(a)).toFloat()), strokeWidth = 2.dp.toPx())
    }
}

private fun DrawScope.drawLabel(text:String, at:Offset, c:LessonCanvasColors, tm:TextMeasurer, align:String="start") {
    val layout = tm.measure(AnnotatedString(text.take(48)), style = TextStyle(color=c.text, fontSize = 11.sp))
    val dx = when (align) { "center" -> -layout.size.width/2f; "end" -> -layout.size.width.toFloat(); else -> 0f }
    drawText(layout, topLeft = Offset(at.x+dx, at.y))
}

data class LessonCanvasColors(val surface:Color,val plotBg:Color,val axis:Color,val grid:Color,val primary:Color,val secondary:Color,val accent:Color,val text:Color) {
    companion object {
        fun fromMaterial(s: ColorScheme) = LessonCanvasColors(
            surface = s.surfaceContainerLow, plotBg = s.surfaceContainerLowest,
            axis = s.onSurface.copy(alpha=.75f), grid = s.outlineVariant.copy(alpha=.35f),
            primary = s.primary, secondary = s.tertiary, accent = s.error, text = s.onSurface
        )
    }
}

/** Safe evaluator: allowlist-only tokenizer + shunting-yard/RPN. No eval/reflection/JS. */
object SafePlotExpression {
    fun compile(raw: String): CompiledExpr? {
        val src = raw.trim().lowercase().replace(" ", "")
        if (src.isEmpty() || src.length > 64) return null
        val tokens = tokenize(src) ?: return null
        if (tokens.size > 48) return null
        val rpn = toRpn(tokens) ?: return null
        return CompiledExpr(rpn)
    }
    // tokenize/toRpn/evalRpn implement allowlist: numbers, x, pi, e, +-*/^, (), sin/cos/tan/sqrt/abs/ln/log/exp
}
class CompiledExpr(private val rpn: List<Token>) {
    fun eval(x: Float): Float? = evalRpn(rpn, x) // returns null for NaN/Inf/domain error
}

// Offline replay: LessonSessionStore reads GZIP JSON -> LessonSession -> LessonCanvas(visual).
// Store path: filesDir/ai-lessons/{sessionId}.json.gz (atomic write .tmp then rename).
object LessonSessionStore {
    fun read(sessionFile: File): String? = runCatching {
        GZIPInputStream(sessionFile.inputStream()).bufferedReader().use { it.readText() }
    }.getOrNull()
}
```

### Skeleton notes
- `isFiniteAndSafe()` validates op bounds/ranges/label lengths; unknown ops never reach renderer.
- `SafePlotExpression.compile()` returns `null` for invalid expr; renderer skips plot (no crash).
- Mapper is deterministic: math y-up -> screen y-down, single transform used by all ops.
- Theme-aware colors come from Material `ColorScheme`; no hardcoded brand colors required.
- Offline replay: load `LessonSession` JSON from GZIP, pass saved `LessonVisual` to `LessonCanvas` unchanged (no AI call).
- `LessonRepository` (separate) owns BYOK/offline gating: `ByokVault.getConfig()`, `AiOfflinePolicy.isOffline(...)`, `AiRestClient.generateStructuredJson(...)`.
- State: keep `LessonSession` in ViewModel/state holder; interrupt appends step/branch but does not mutate existing visuals list.

## 6) Integration contract (minimal, reuse existing infra)

- Reuse `ByokVault.getConfig(context)` for key/model/provider.
- Reuse `AiOfflinePolicy.isOffline/messageFor` before/after calls; show `Needs internet` / `Retry`.
- Reuse `AiRestClient.generateStructuredJson` for `planPass` and `teachStep` (JSON-only). Add one repair retry on parse/validation failure; fallback to existing plain `solveDoubt()` text path.
- Reuse `RevisionDeckStore` / `StudyHistoryStore` / `ReviewScheduler` for wrap-up handoff (out of canvas scope).
- New files only (when implementing): `LessonModels.kt`, `LessonPrompts.kt`, `LessonRepository.kt`, `LessonSessionStore.kt`, `LessonCanvas.kt`, `LessonScreen.kt`.

## 7) Acceptance checks (for future impl)

- Unit: schema validator rejects unknown op, NaN/Inf, out-of-range, >20 ops, >3 visuals, >5 steps.
- Unit: expression evaluator accepts `5-4.9*x^2`, rejects `Math.sin(x)`, `x;drop()`, deep nesting, `x^999`.
- Unit: GZIP lesson session round-trip preserves visuals/quiz/steps.
- Manual: airplane mode replays saved lesson; no-key shows disabled CTA; bad AI JSON falls back to plain answer; interrupt appends step without canvas reset; Vivo Y33s smooth scroll.
