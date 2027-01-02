package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NexoraThemeExtras

internal sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Bullet(val marker: String, val text: String) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data object SpacerBlock : MarkdownBlock
}

internal fun parseMarkdownBlocks(raw: String): List<MarkdownBlock> {
    val lines = raw.replace("\r\n", "\n").split('\n')
    val blocks = mutableListOf<MarkdownBlock>()
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        when {
            trimmed.startsWith("```") -> {
                val lang = trimmed.removePrefix("```").trim()
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines.add(lines[i])
                    i++
                }
                blocks.add(MarkdownBlock.CodeBlock(lang, codeLines.joinToString("\n")))
            }
            trimmed.isEmpty() -> {
                if (blocks.isNotEmpty() && blocks.last() !is MarkdownBlock.SpacerBlock) {
                    blocks.add(MarkdownBlock.SpacerBlock)
                }
            }
            trimmed.startsWith("### ") -> blocks.add(MarkdownBlock.Heading(3, trimmed.removePrefix("### ").trim()))
            trimmed.startsWith("## ") -> blocks.add(MarkdownBlock.Heading(2, trimmed.removePrefix("## ").trim()))
            trimmed.startsWith("# ") -> blocks.add(MarkdownBlock.Heading(1, trimmed.removePrefix("# ").trim()))
            trimmed.startsWith("> ") -> blocks.add(MarkdownBlock.Quote(trimmed.removePrefix("> ").trim()))
            trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                blocks.add(MarkdownBlock.Bullet("•", trimmed.drop(2).trim()))
            }
            NUMBERED_REGEX.matches(trimmed) -> {
                val m = NUMBERED_REGEX.find(trimmed)!!
                blocks.add(MarkdownBlock.Bullet("${m.groupValues[1]}.", m.groupValues[2].trim()))
            }
            else -> blocks.add(MarkdownBlock.Paragraph(line))
        }
        i++
    }
    return blocks
}

private val NUMBERED_REGEX = Regex("^(\\d+)\\.\\s+(.+)$")

@Composable
fun NexoraMarkdownText(
    text: String,
    modifier: Modifier = Modifier,
    isStreaming: Boolean = false,
    onCopyCode: ((String) -> Unit)? = null,
    onOpenInDevLab: ((String) -> Unit)? = null
) {
    val blocks = remember(text) { parseMarkdownBlocks(text) }
    val primaryText = MaterialTheme.colorScheme.onSurface
    val accent = NexoraThemeExtras.colors.accentBlue
    val codeBg = MaterialTheme.colorScheme.surfaceVariant
    val subtleBorder = NexoraThemeExtras.colors.cardBorderSubtle
    val secondaryText = NexoraThemeExtras.colors.textSecondary

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        blocks.forEachIndexed { idx, block ->
            val showCursor = isStreaming && idx == blocks.lastIndex
            when (block) {
                is MarkdownBlock.SpacerBlock -> Spacer(modifier = Modifier.height(5.dp))
                is MarkdownBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = formatInlineMarkdown(block.text, accent, codeBg, showCursor),
                        style = style,
                        color = primaryText,
                        modifier = Modifier.padding(top = if (idx == 0) 0.dp else 4.dp)
                    )
                }
                is MarkdownBlock.Bullet -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = block.marker,
                            style = MaterialTheme.typography.bodyMedium,
                            color = accent,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.width(if (block.marker.length > 1) 20.dp else 14.dp)
                        )
                        Text(
                            text = formatInlineMarkdown(block.text, accent, codeBg, showCursor),
                            style = MaterialTheme.typography.bodyMedium,
                            color = primaryText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is MarkdownBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(codeBg.copy(alpha = 0.65f))
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(22.dp)
                                .background(accent)
                        )
                        Text(
                            text = formatInlineMarkdown(block.text, accent, codeBg, showCursor),
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = secondaryText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                is MarkdownBlock.CodeBlock -> {
                    CodeBlockCard(
                        language = block.language.ifBlank { "code" },
                        code = block.code,
                        borderColor = subtleBorder,
                        onCopy = onCopyCode,
                        onOpenInDevLab = if (
                            onOpenInDevLab != null &&
                            block.language.lowercase() in setOf("html", "htm", "svg", "css", "js", "javascript")
                        ) onOpenInDevLab else null
                    )
                }
                is MarkdownBlock.Paragraph -> {
                    Text(
                        text = formatInlineMarkdown(block.text, accent, codeBg, showCursor),
                        style = MaterialTheme.typography.bodyMedium,
                        color = primaryText
                    )
                }
            }
        }
    }
}

private fun formatInlineMarkdown(
    input: String,
    accent: Color,
    codeBg: Color,
    appendCursor: Boolean
): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < input.length) {
        when {
            input.startsWith("**", i) -> {
                val end = input.indexOf("**", i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold))
                    append(input.substring(i + 2, end))
                    pop()
                    i = end + 2
                } else {
                    append(input[i])
                    i++
                }
            }
            input[i] == '`' -> {
                val end = input.indexOf('`', i + 1)
                if (end > i + 1) {
                    pushStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMono,
                            fontSize = 12.sp,
                            color = accent,
                            background = codeBg
                        )
                    )
                    append(" ${input.substring(i + 1, end)} ")
                    pop()
                    i = end + 1
                } else {
                    append(input[i])
                    i++
                }
            }
            input[i] == '*' && i + 1 < input.length && input[i + 1] != ' ' -> {
                val end = input.indexOf('*', i + 1)
                if (end > i + 1) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(input.substring(i + 1, end))
                    pop()
                    i = end + 1
                } else {
                    append(input[i])
                    i++
                }
            }
            else -> {
                append(input[i])
                i++
            }
        }
    }
    if (appendCursor) {
        pushStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold))
        append(" ▍")
        pop()
    }
}

@Composable
private fun CodeBlockCard(
    language: String,
    code: String,
    borderColor: Color,
    onCopy: ((String) -> Unit)?,
    onOpenInDevLab: ((String) -> Unit)?
) {
    val isDark = NexoraThemeExtras.colors.isDark
    val panelBg = if (isDark) Color(0xFF0D1117) else Color(0xFFF3F6FA)
    val headerBg = if (isDark) Color(0xFF161B24) else Color(0xFFE6ECF4)
    val highlighted = remember(code, isDark) { highlightCode(code, isDark) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = panelBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg)
                    .padding(start = 12.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = language.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = NexoraThemeExtras.colors.textSecondary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onOpenInDevLab != null) {
                        IconButton(onClick = { onOpenInDevLab(code) }) {
                            Icon(
                                imageVector = Icons.Outlined.Code,
                                contentDescription = "Open snippet in Dev Lab",
                                tint = NexoraThemeExtras.colors.accentBlue,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (onCopy != null) {
                        IconButton(onClick = { onCopy(code) }) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copy code block",
                                tint = NexoraThemeExtras.colors.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Text(
                    text = highlighted,
                    fontFamily = JetBrainsMono,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

private val CODE_KEYWORDS = setOf(
    "fun", "val", "var", "class", "interface", "object", "return", "if", "else", "when",
    "for", "while", "import", "package", "private", "public", "override", "suspend", "data",
    "def", "from", "async", "await", "const", "let", "function", "export", "true", "false",
    "null", "None", "try", "catch", "finally", "throw", "in", "is", "as", "new", "return"
)

private fun highlightCode(code: String, isDark: Boolean): AnnotatedString = buildAnnotatedString {
    val defaultColor = if (isDark) Color(0xFFE6EDF3) else Color(0xFF1F2937)
    val keywordColor = if (isDark) Color(0xFF7AA7FF) else Color(0xFF2554C7)
    val stringColor = if (isDark) Color(0xFF86D9A5) else Color(0xFF137333)
    val commentColor = if (isDark) Color(0xFF7D8A9E) else Color(0xFF6B7280)
    val numberColor = if (isDark) Color(0xFFF2C27B) else Color(0xFFB45309)

    var i = 0
    while (i < code.length) {
        val ch = code[i]
        when {
            code.startsWith("//", i) || (ch == '#' && (i == 0 || code[i - 1] == '\n' || code[i - 1] == ' ')) -> {
                val end = code.indexOf('\n', i).let { if (it == -1) code.length else it }
                pushStyle(SpanStyle(color = commentColor, fontStyle = FontStyle.Italic))
                append(code.substring(i, end))
                pop()
                i = end
            }
            ch == '"' || ch == '\'' -> {
                val quote = ch
                var end = i + 1
                while (end < code.length) {
                    if (code[end] == '\\') {
                        end += 2
                    } else if (code[end] == quote) {
                        end++
                        break
                    } else {
                        end++
                    }
                }
                pushStyle(SpanStyle(color = stringColor))
                append(code.substring(i, end.coerceAtMost(code.length)))
                pop()
                i = end
            }
            ch.isDigit() -> {
                var end = i + 1
                while (end < code.length && (code[end].isDigit() || code[end] == '.')) end++
                pushStyle(SpanStyle(color = numberColor))
                append(code.substring(i, end))
                pop()
                i = end
            }
            ch.isLetter() || ch == '_' -> {
                var end = i + 1
                while (end < code.length && (code[end].isLetterOrDigit() || code[end] == '_')) end++
                val word = code.substring(i, end)
                pushStyle(
                    SpanStyle(
                        color = if (word in CODE_KEYWORDS) keywordColor else defaultColor,
                        fontWeight = if (word in CODE_KEYWORDS) FontWeight.Medium else FontWeight.Normal
                    )
                )
                append(word)
                pop()
                i = end
            }
            else -> {
                pushStyle(SpanStyle(color = defaultColor))
                append(ch)
                pop()
                i++
            }
        }
    }
}
