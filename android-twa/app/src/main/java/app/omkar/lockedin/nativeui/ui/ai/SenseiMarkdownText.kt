package app.omkar.lockedin.nativeui.ui.ai
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.stem.LatexBlockView
import app.omkar.lockedin.nativeui.ui.stem.MoleculeCatalog
import app.omkar.lockedin.nativeui.ui.stem.MoleculeEntry

/**
 * M4 + M9: Compose-native Markdown + LaTeX renderer for Sensei responses.
 * Handles headings (`#`, `##`, `###`), bold (`**...**`), italic (`*...*`),
 * inline code (`` `...` ``), fenced code blocks, bullet/numbered lists,
 * links (`[label](url)`), and display `$$...$$` / inline `$...$` equations.
 */
sealed class MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock()
    data class Paragraph(val text: String) : MdBlock()
    data class BulletItem(val marker: String, val text: String) : MdBlock()
    data class CodeBlock(val language: String, val code: String) : MdBlock()
    data class MathBlock(val latex: String) : MdBlock()
}

object SenseiMarkdownParser {
    private val NUMBERED_REGEX = Regex("""^(\d+\.)\s+(.*)$""")

    fun parse(raw: String): List<MdBlock> {
        val blocks = mutableListOf<MdBlock>()
        val lines = raw.replace("\r\n", "\n").split('\n')
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            // Fenced code block
            if (trimmed.startsWith("```")) {
                val lang = trimmed.removePrefix("```").trim()
                val sb = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    if (sb.isNotEmpty()) sb.append('\n')
                    sb.append(lines[i])
                    i++
                }
                i++ // skip closing fence
                blocks.add(MdBlock.CodeBlock(lang, sb.toString()))
                continue
            }

            // Display math block $$ ... $$
            if (trimmed.startsWith("$$")) {
                if (trimmed.endsWith("$$") && trimmed.length > 4) {
                    blocks.add(MdBlock.MathBlock(trimmed.removePrefix("$$").removeSuffix("$$").trim()))
                    i++
                    continue
                }
                val sb = StringBuilder(trimmed.removePrefix("$$"))
                i++
                while (i < lines.size && !lines[i].trim().endsWith("$$")) {
                    sb.append('\n').append(lines[i])
                    i++
                }
                if (i < lines.size) {
                    sb.append('\n').append(lines[i].trim().removeSuffix("$$"))
                    i++
                }
                blocks.add(MdBlock.MathBlock(sb.toString().trim()))
                continue
            }

            if (trimmed.isEmpty()) {
                i++
                continue
            }

            when {
                trimmed.startsWith("### ") -> blocks.add(MdBlock.Heading(3, trimmed.removePrefix("### ").trim()))
                trimmed.startsWith("## ") -> blocks.add(MdBlock.Heading(2, trimmed.removePrefix("## ").trim()))
                trimmed.startsWith("# ") -> blocks.add(MdBlock.Heading(1, trimmed.removePrefix("# ").trim()))
                trimmed.startsWith("- ") || trimmed.startsWith("* ") ->
                    blocks.add(MdBlock.BulletItem("•", trimmed.drop(2).trim()))
                NUMBERED_REGEX.matches(trimmed) -> {
                    val m = NUMBERED_REGEX.matchEntire(trimmed)
                    if (m != null) {
                        blocks.add(MdBlock.BulletItem(m.groupValues[1], m.groupValues[2].trim()))
                    } else {
                        blocks.add(MdBlock.Paragraph(trimmed))
                    }
                }
                else -> blocks.add(MdBlock.Paragraph(trimmed))
            }
            i++
        }
        return blocks
    }
}

@Composable
fun SenseiMarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val blocks = remember(markdown) { SenseiMarkdownParser.parse(markdown) }
    val mentionedMolecules = remember(markdown) { MoleculeCatalog.detectMentions(markdown).take(4) }
    var selectedMolecule by remember { mutableStateOf<MoleculeEntry?>(null) }

    selectedMolecule?.let { mol ->
        GlassAlertDialog(
            onDismissRequest = { selectedMolecule = null },
            title = { Text(stringResource(R.string.molecule_chip_label, mol.name, mol.formula)) },
            text = { Text(stringResource(R.string.molecule_pubchem_cid, mol.pubChemCid)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val url = "https://pubchem.ncbi.nlm.nih.gov/compound/${mol.pubChemCid}"
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                        selectedMolecule = null
                    }
                ) {
                    Text(stringResource(R.string.molecule_pubchem_open))
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedMolecule = null }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (block in blocks) {
            when (block) {
                is MdBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleMedium
                        2 -> MaterialTheme.typography.titleSmall
                        else -> MaterialTheme.typography.labelLarge
                    }
                    val annotated = remember(block.text, primary, codeBg) {
                        formatInlineMarkdown(block.text, primary, codeBg)
                    }
                    Text(
                        text = annotated,
                        style = style.copy(fontWeight = FontWeight.SemiBold),
                        color = textColor
                    )
                }

                is MdBlock.Paragraph -> {
                    val annotated = remember(block.text, primary, codeBg) {
                        formatInlineMarkdown(block.text, primary, codeBg)
                    }
                    val hasLinks = remember(annotated) {
                        annotated.getStringAnnotations(tag = "URL", start = 0, end = annotated.length).isNotEmpty()
                    }
                    var layoutResult by remember(annotated) { mutableStateOf<TextLayoutResult?>(null) }
                    Text(
                        text = annotated,
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor,
                        onTextLayout = { layoutResult = it },
                        modifier = if (hasLinks) {
                            Modifier.pointerInput(annotated) {
                                detectTapGestures { pos ->
                                    val offset = layoutResult?.getOffsetForPosition(pos) ?: return@detectTapGestures
                                    val url = annotated.getStringAnnotations(tag = "URL", start = offset, end = offset)
                                        .firstOrNull()?.item ?: return@detectTapGestures
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }
                                }
                            }
                        } else {
                            Modifier
                        }
                    )
                }

                is MdBlock.BulletItem -> {
                    val annotated = remember(block.text, primary, codeBg) {
                        formatInlineMarkdown(block.text, primary, codeBg)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = block.marker,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = primary
                        )
                        Text(
                            text = annotated,
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MdBlock.CodeBlock -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(codeBg)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = block.code,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = textColor
                        )
                    }
                }

                is MdBlock.MathBlock -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(codeBg.copy(alpha = 0.55f))
                            .padding(vertical = 4.dp)
                    ) {
                        LatexBlockView(latex = block.latex, displayMode = true)
                    }
                }
            }
        }
        if (mentionedMolecules.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(mentionedMolecules, key = { it.slug }) { mol ->
                    AssistChip(
                        onClick = { selectedMolecule = mol },
                        label = { Text(stringResource(R.string.molecule_chip_label, mol.name, mol.formula), maxLines = 1) }
                    )
                }
            }
        }
    }
}

private val INLINE_TOKEN_REGEX = Regex(
    """(\*\*\*(.+?)\*\*\*)|(\*\*(.+?)\*\*)|(\*([^*]+?)\*)|(`([^`]+)`)|(\$[^$\n]+\$)|(\[([^\]]+)]\(([^)]+)\))"""
)

internal fun formatInlineMarkdown(
    text: String,
    linkColor: Color,
    codeBg: Color
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in INLINE_TOKEN_REGEX.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        val token = match.value
        when {
            token.startsWith("***") && token.endsWith("***") && token.length > 6 -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic))
                append(token.removePrefix("***").removeSuffix("***"))
                pop()
            }
            token.startsWith("**") && token.endsWith("**") && token.length > 4 -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                val inner = token.removePrefix("**").removeSuffix("**")
                if (inner.contains("*")) {
                    append(formatInlineMarkdown(inner, linkColor, codeBg))
                } else {
                    append(inner)
                }
                pop()
            }
            token.startsWith("*") && token.endsWith("*") && token.length > 2 -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(token.removePrefix("*").removeSuffix("*"))
                pop()
            }
            token.startsWith("`") && token.endsWith("`") -> {
                pushStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg))
                append(token.removePrefix("`").removeSuffix("`"))
                pop()
            }
            token.startsWith("$") && token.endsWith("$") -> {
                pushStyle(SpanStyle(fontFamily = FontFamily.Monospace, fontStyle = FontStyle.Italic, color = linkColor))
                append(prettifyInlineLatex(token.removePrefix("$").removeSuffix("$")))
                pop()
            }
            token.startsWith("[") && token.contains("](") -> {
                val close = token.indexOf("](")
                val label = token.substring(1, close)
                val url = token.substring(close + 2, token.length - 1)
                pushStringAnnotation(tag = "URL", annotation = url)
                pushStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
                append(label)
                pop()
                pop()
            }
            else -> append(token)
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

private fun prettifyInlineLatex(raw: String): String = raw
    .replace("\\frac", "")
    .replace("\\sqrt", "√")
    .replace("\\times", "×")
    .replace("\\cdot", "·")
    .replace("\\pm", "±")
    .replace("\\leq", "≤")
    .replace("\\geq", "≥")
    .replace("\\neq", "≠")
    .replace("\\infty", "∞")
    .replace("\\pi", "π")
    .replace("\\theta", "θ")
    .replace("\\omega", "ω")
    .replace("\\alpha", "α")
    .replace("\\beta", "β")
    .replace("\\gamma", "γ")
    .replace("\\Delta", "Δ")
    .replace("\\lambda", "λ")
    .replace("\\mu", "μ")
    .replace("\\varepsilon", "ε")
    .replace("\\vec", "")
    .replace("\\oint", "∮")
    .replace("\\int", "∫")
    .replace("\\sum", "∑")
    .replace("\\to", "→")
    .replace("{", "")
    .replace("}", "")
    .trim()
