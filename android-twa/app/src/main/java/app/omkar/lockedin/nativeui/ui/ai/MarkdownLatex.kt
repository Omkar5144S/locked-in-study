package app.omkar.lockedin.nativeui.ui.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.omkar.lockedin.nativeui.ai.TutorMode
import app.omkar.lockedin.nativeui.ui.math.FormulaCanvas
import app.omkar.lockedin.nativeui.ui.math.FormulaParser
import app.omkar.lockedin.nativeui.ui.math.FormulaRenderer
import app.omkar.lockedin.nativeui.ui.math.TextOrFormulaSegment
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LockedInTypography
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary

enum class InlineRunStyle {
    PLAIN,
    BOLD,
    ITALIC,
    CODE
}

data class InlineRun(
    val text: String,
    val style: InlineRunStyle
)

/**
 * Pure-JVM Markdown + inline LaTeX parser and preview stripper shared across
 * AI Doubt answers, Recent Doubts previews, and TTS speech cleanup.
 */
object MarkdownLatexParser {

    fun parseInlineRuns(text: String): List<InlineRun> {
        if (text.isEmpty()) return emptyList()
        val runs = mutableListOf<InlineRun>()
        val plainBuf = StringBuilder()

        fun flushPlain() {
            if (plainBuf.isNotEmpty()) {
                runs.add(InlineRun(plainBuf.toString(), InlineRunStyle.PLAIN))
                plainBuf.setLength(0)
            }
        }

        var idx = 0
        while (idx < text.length) {
            if (text.startsWith("**", idx)) {
                val end = text.indexOf("**", idx + 2)
                if (end > idx + 2) {
                    flushPlain()
                    runs.add(InlineRun(text.substring(idx + 2, end), InlineRunStyle.BOLD))
                    idx = end + 2
                    continue
                }
            }
            if (text[idx] == '`') {
                val end = text.indexOf('`', idx + 1)
                if (end > idx + 1) {
                    flushPlain()
                    runs.add(InlineRun(text.substring(idx + 1, end), InlineRunStyle.CODE))
                    idx = end + 1
                    continue
                }
            }
            if (text[idx] == '*' && !text.startsWith("**", idx)) {
                val end = text.indexOf('*', idx + 1)
                if (end > idx + 1 && !text.substring(idx + 1, end).contains('\n')) {
                    flushPlain()
                    runs.add(InlineRun(text.substring(idx + 1, end), InlineRunStyle.ITALIC))
                    idx = end + 1
                    continue
                }
            }
            plainBuf.append(text[idx])
            idx++
        }
        flushPlain()
        return runs
    }

    fun stripMarkdownForPreview(markdown: String): String {
        if (markdown.isBlank()) return ""
        val lines = markdown.replace("\r\n", "\n").split("\n")
        val cleanedLines = lines.mapNotNull { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("```")) return@mapNotNull null
            val withoutHeading = trimmed.replace(Regex("^#{1,6}\\s+"), "")
            val segments = FormulaParser.splitTextAndFormulas(withoutHeading)
            val lineText = buildString {
                segments.forEach { seg ->
                    when (seg) {
                        is TextOrFormulaSegment.Plain -> {
                            parseInlineRuns(seg.text).forEach { run ->
                                append(run.text)
                            }
                        }
                        is TextOrFormulaSegment.Formula -> {
                            append(seg.latex)
                        }
                    }
                }
            }
            // Strip any stray unclosed ** or ` markers
            lineText.replace("**", "").replace("`", "").trim().takeIf { it.isNotEmpty() }
        }
        return cleanedLines.joinToString(" ").replace(Regex("\\s+"), " ").trim()
    }

    fun splitLineSegments(line: String): List<TextOrFormulaSegment> =
        FormulaParser.splitTextAndFormulas(line)

    fun formatTutorModeLabel(mode: TutorMode): String = mode.label
}

fun parseInlineMarkdown(
    text: String,
    boldColor: Color = TextPrimary,
    codeColor: Color = EmeraldFocus,
    codeBackground: Color = ObsidianBg
): AnnotatedString = buildAnnotatedString {
    appendInlineRuns(text, boldColor, codeColor, codeBackground)
}

private fun AnnotatedString.Builder.appendInlineRuns(
    text: String,
    boldColor: Color = TextPrimary,
    codeColor: Color = EmeraldFocus,
    codeBackground: Color = ObsidianBg
) {
    MarkdownLatexParser.parseInlineRuns(text).forEach { run ->
        when (run.style) {
            InlineRunStyle.PLAIN -> append(run.text)
            InlineRunStyle.BOLD -> withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = boldColor)) {
                append(run.text)
            }
            InlineRunStyle.ITALIC -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                append(run.text)
            }
            InlineRunStyle.CODE -> withStyle(
                SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    color = codeColor,
                    background = codeBackground
                )
            ) {
                append(run.text)
            }
        }
    }
}

@Composable
fun FormattedMarkdownAnswer(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val lines = remember(markdown) { markdown.replace("\r\n", "\n").split("\n") }
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val inlineFontSizeSp = 15f
    val inlineFontSizePx = with(density) { inlineFontSizeSp.sp.toPx() }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            if (trimmed.startsWith("```")) {
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines.add(lines[i])
                    i++
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(ObsidianBg)
                        .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusSm))
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        text = codeLines.joinToString("\n"),
                        fontFamily = FontFamily.Monospace,
                        style = LockedInTypography.bodySmall,
                        lineHeight = 18.sp,
                        color = EmeraldFocus
                    )
                }
            } else if (trimmed.startsWith("$$") || trimmed.startsWith("\\[")) {
                val endMarker = if (trimmed.startsWith("$$")) "$$" else "\\]"
                val mathLines = mutableListOf<String>()
                val firstRemainder = trimmed.removePrefix("$$").removePrefix("\\[")
                if (firstRemainder.endsWith(endMarker) && firstRemainder.length > endMarker.length) {
                    mathLines.add(firstRemainder.removeSuffix(endMarker).trim())
                } else {
                    if (firstRemainder.isNotBlank()) mathLines.add(firstRemainder)
                    i++
                    while (i < lines.size) {
                        val cur = lines[i].trim()
                        if (cur.endsWith(endMarker)) {
                            val before = cur.removeSuffix(endMarker).trim()
                            if (before.isNotBlank()) mathLines.add(before)
                            break
                        }
                        mathLines.add(lines[i])
                        i++
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(ObsidianBg)
                        .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusSm))
                        .padding(horizontal = Dimens.space3, vertical = 10.dp)
                ) {
                    FormulaCanvas(
                        latex = mathLines.joinToString(" "),
                        color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright,
                        fontSizeSp = 17f
                    )
                }
            } else if (trimmed.startsWith("### ") || trimmed.startsWith("## ") || trimmed.startsWith("# ")) {
                val heading = trimmed.dropWhile { it == '#' }.trim()
                Text(
                    text = parseInlineMarkdown(heading),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright
                )
            } else if (trimmed.isNotEmpty()) {
                InlineMarkdownLatexText(text = trimmed)
            }
            i++
        }
    }
}

/**
 * Single-block Markdown + inline LaTeX renderer with precomputed formula segments
 * so LazyColumn items (CBT options, PYQ cards) avoid re-parsing on scroll.
 */
@Composable
fun InlineMarkdownLatexText(
    text: String,
    modifier: Modifier = Modifier,
    textColor: Color = TextPrimary,
    formulaColor: Color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright,
    fontSizeSp: Float = 15f
) {
    val trimmed = remember(text) { text.trim() }
    if (trimmed.isEmpty()) return
    val segments = remember(trimmed) { MarkdownLatexParser.splitLineSegments(trimmed) }
    val hasFormula = remember(segments) { segments.any { it is TextOrFormulaSegment.Formula } }
    if (!hasFormula) {
        Text(
            text = remember(trimmed, textColor) { parseInlineMarkdown(trimmed, boldColor = textColor) },
            style = MaterialTheme.typography.bodyMedium,
            color = textColor,
            lineHeight = 21.sp,
            modifier = modifier
        )
        return
    }
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val inlineFontSizePx = with(density) { fontSizeSp.sp.toPx() }
    val inlineContent = remember(segments, textColor, formulaColor, fontSizeSp, density.density) {
        val map = mutableMapOf<String, InlineTextContent>()
        var formulaCounter = 0
        segments.forEach { seg ->
            if (seg is TextOrFormulaSegment.Formula) {
                val id = "math_${formulaCounter++}"
                val parsedNode = FormulaParser.parse(seg.latex)
                val measured = FormulaRenderer.measure(
                    node = parsedNode,
                    textMeasurer = textMeasurer,
                    fontSizePx = inlineFontSizePx,
                    density = density.density
                )
                val widthSp = with(density) { (measured.width + 4f).toSp() }
                val heightSp = with(density) {
                    measured.height.coerceAtLeast(inlineFontSizePx * 1.1f).toSp()
                }
                map[id] = InlineTextContent(
                    placeholder = Placeholder(
                        width = widthSp,
                        height = heightSp,
                        placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                    )
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        FormulaCanvas(
                            latex = seg.latex,
                            color = formulaColor,
                            fontSizeSp = fontSizeSp
                        )
                    }
                }
            }
        }
        map
    }
    val annotated = remember(segments, textColor) {
        buildAnnotatedString {
            var formulaCounter = 0
            segments.forEach { seg ->
                when (seg) {
                    is TextOrFormulaSegment.Plain -> {
                        if (seg.text.isNotEmpty()) {
                            appendInlineRuns(seg.text, boldColor = textColor)
                        }
                    }
                    is TextOrFormulaSegment.Formula -> {
                        val id = "math_${formulaCounter++}"
                        appendInlineContent(id, "[${seg.latex}]")
                    }
                }
            }
        }
    }
    Text(
        text = annotated,
        inlineContent = inlineContent,
        style = MaterialTheme.typography.bodyMedium,
        color = textColor,
        lineHeight = 22.sp,
        modifier = modifier
    )
}
