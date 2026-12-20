package com.example.stonechat_ai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.stonechat_ai.R
import kotlinx.coroutines.delay

internal sealed interface MarkdownBlock {
    data class Paragraph(val text: String) : MarkdownBlock
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Code(val language: String, val code: String) : MarkdownBlock
    data class ListBlock(val items: List<MarkdownListItem>) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MarkdownBlock
    data object Divider : MarkdownBlock
}

internal data class MarkdownListItem(
    val text: String,
    val depth: Int = 0,
    val ordered: Boolean = false,
)

internal fun parseMarkdown(markdown: String): List<MarkdownBlock> {
    val lines = markdown.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val blocks = mutableListOf<MarkdownBlock>()
    val paragraph = mutableListOf<String>()
    fun flushParagraph() {
        if (paragraph.isNotEmpty()) {
            blocks += MarkdownBlock.Paragraph(paragraph.joinToString("\n").trim())
            paragraph.clear()
        }
    }
    var index = 0
    while (index < lines.size) {
        val line = lines[index]
        val next = lines.getOrNull(index + 1)
        when {
            line.trimStart().startsWith("```") -> {
                flushParagraph()
                val language = line.trim().removePrefix("```").trim()
                val code = mutableListOf<String>()
                index++
                while (index < lines.size && !lines[index].trimStart().startsWith("```")) {
                    code += lines[index]
                    index++
                }
                blocks += MarkdownBlock.Code(language, code.joinToString("\n"))
            }
            line.isBlank() -> flushParagraph()
            next != null && isTableHeader(line, next) -> {
                flushParagraph()
                val header = splitTableRow(line).orEmpty()
                val rows = mutableListOf<List<String>>()
                index += 2
                while (index < lines.size) {
                    val rowLine = lines[index]
                    if (rowLine.isBlank() || '|' !in rowLine) break
                    val cells = splitTableRow(rowLine) ?: break
                    if (cells.size == 1 && cells[0].isBlank()) break
                    rows += cells
                    index++
                }
                index--
                val columnCount = header.size.coerceAtLeast(1)
                fun List<String>.normalized() = List(columnCount) { getOrElse(it) { "" }.trim() }
                blocks += MarkdownBlock.Table(
                    headers = header.normalized(),
                    rows = rows.map { it.normalized() },
                )
            }
            DIVIDER_REGEX.matches(line) -> {
                flushParagraph()
                blocks += MarkdownBlock.Divider
            }
            HEADING_REGEX.matches(line) -> {
                flushParagraph()
                val match = HEADING_REGEX.find(line)!!
                blocks += MarkdownBlock.Heading(match.groupValues[1].length, match.groupValues[2])
            }
            isListItem(line) -> {
                flushParagraph()
                val items = mutableListOf<MarkdownListItem>()
                val indentStack = mutableListOf(line.leadingIndent())
                while (index < lines.size) {
                    val itemLine = lines[index]
                    val trimmed = itemLine.trimStart()
                    val ordered = ORDERED_REGEX.matchEntire(trimmed)
                    val bullet = BULLET_REGEX.matchEntire(trimmed)
                    if (ordered == null && bullet == null) break
                    val indent = itemLine.leadingIndent()
                    while (indentStack.size > 1 && indent < indentStack.last()) {
                        indentStack.removeAt(indentStack.lastIndex)
                    }
                    if (indent > indentStack.last()) indentStack += indent
                    items += MarkdownListItem(
                        text = (ordered ?: bullet)!!.groupValues[1].trim(),
                        depth = indentStack.lastIndex,
                        ordered = ordered != null,
                    )
                    index++
                }
                index--
                blocks += MarkdownBlock.ListBlock(items)
            }
            line.trimStart().startsWith(">") -> {
                flushParagraph()
                val quote = mutableListOf<String>()
                while (index < lines.size && lines[index].trimStart().startsWith(">")) {
                    quote += lines[index].trimStart().removePrefix(">").trimStart()
                    index++
                }
                index--
                blocks += MarkdownBlock.Quote(quote.joinToString("\n"))
            }
            else -> paragraph += line
        }
        index++
    }
    flushParagraph()
    return blocks.filter { it !is MarkdownBlock.Paragraph || it.text.isNotBlank() }
}

@Composable
fun MarkdownText(markdown: String, modifier: Modifier = Modifier) {
    val blocks = remember(markdown) { parseMarkdown(markdown) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Code -> CodeBlock(block)
                is MarkdownBlock.Heading -> Text(
                    inlineMarkdown(block.text),
                    style = when (block.level) {
                        1 -> MaterialTheme.typography.headlineSmall
                        2 -> MaterialTheme.typography.titleLarge
                        else -> MaterialTheme.typography.titleMedium
                    },
                    fontWeight = FontWeight.SemiBold,
                )
                is MarkdownBlock.Paragraph -> Text(inlineMarkdown(block.text), style = MaterialTheme.typography.bodyLarge)
                is MarkdownBlock.Quote -> Text(
                    inlineMarkdown(block.text),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontStyle = FontStyle.Italic,
                    style = MaterialTheme.typography.bodyLarge,
                )
                is MarkdownBlock.ListBlock -> MarkdownList(block.items)
                is MarkdownBlock.Table -> MarkdownTable(block)
                MarkdownBlock.Divider -> HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }
    }
}

@Composable
private fun MarkdownList(items: List<MarkdownListItem>) {
    val counters = IntArray(MAX_LIST_DEPTH + 1)
    var previousDepth = 0
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { item ->
            val depth = item.depth.coerceIn(0, MAX_LIST_DEPTH)
            if (depth <= previousDepth) {
                for (deeper in depth + 1..MAX_LIST_DEPTH) counters[deeper] = 0
            }
            previousDepth = depth
            val marker = if (item.ordered) {
                counters[depth] += 1
                "${counters[depth]}."
            } else {
                counters[depth] = 0
                "•"
            }
            Row(
                modifier = Modifier.padding(start = (depth * 18).dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    marker,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (item.ordered) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
                Text(
                    inlineMarkdown(item.text),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@Composable
private fun MarkdownTable(table: MarkdownBlock.Table) {
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, borderColor, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            table.headers.forEach { cell ->
                TableCell(cell, header = true, modifier = Modifier.weight(1f))
            }
        }
        table.rows.forEach { row ->
            HorizontalDivider(color = borderColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f)),
            ) {
                row.forEach { cell ->
                    TableCell(cell, header = false, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TableCell(content: String, header: Boolean, modifier: Modifier) {
    Box(modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
        if (content.isBlank()) {
            Text(" ", style = MaterialTheme.typography.bodyMedium)
        } else {
            Text(
                inlineMarkdown(content),
                style = if (header) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
                fontWeight = if (header) FontWeight.SemiBold else null,
            )
        }
    }
}

@Composable
private fun CodeBlock(block: MarkdownBlock.Code) {
    val copyText = rememberCopyText()
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }
    val palette = if (MaterialTheme.colorScheme.surfaceVariant.luminance() < 0.5f) {
        DarkCodePalette
    } else {
        LightCodePalette
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                block.language.ifBlank { "code" },
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = {
                copyText(block.code)
                copied = true
            }) {
                StonechatIcon(
                    if (copied) R.drawable.ic_check else R.drawable.ic_copy,
                    null,
                    Modifier.size(18.dp),
                )
                Text(if (copied) " Copied" else " Copy", modifier = Modifier.padding(start = 4.dp))
            }
        }
        SelectionContainer {
            Text(
                highlightedCode(block.code, palette),
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun inlineMarkdown(text: String): AnnotatedString {
    val codeColor = MaterialTheme.colorScheme.primary
    val linkColor = MaterialTheme.colorScheme.primary
    return remember(text, codeColor, linkColor) {
        buildInlineMarkdown(text, codeColor, linkColor)
    }
}

internal fun buildInlineMarkdown(text: String, codeColor: Color, linkColor: Color): AnnotatedString =
    buildAnnotatedString { appendInlineMarkdown(text, codeColor, linkColor) }

private fun AnnotatedString.Builder.appendInlineMarkdown(text: String, codeColor: Color, linkColor: Color) {
    var cursor = 0
    INLINE_REGEX.findAll(text).forEach { match ->
        append(text.substring(cursor, match.range.first))
        val groups = match.groups
        when {
            groups[1] != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)) {
                appendInlineMarkdown(groups[1]!!.value, codeColor, linkColor)
            }
            groups[2] != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)) {
                appendInlineMarkdown(groups[2]!!.value, codeColor, linkColor)
            }
            groups[3] != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                appendInlineMarkdown(groups[3]!!.value, codeColor, linkColor)
            }
            groups[4] != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                appendInlineMarkdown(groups[4]!!.value, codeColor, linkColor)
            }
            groups[5] != null -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                appendInlineMarkdown(groups[5]!!.value, codeColor, linkColor)
            }
            groups[6] != null -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = codeColor)) {
                append(groups[6]!!.value)
            }
            groups[7] != null -> {
                val label = groups[7]!!.value
                val url = groups[8]!!.value.trim()
                if (url.startsWith("https://") || url.startsWith("http://") || url.startsWith("mailto:")) {
                    withLink(LinkAnnotation.Url(url)) {
                        withStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)) {
                            appendInlineMarkdown(label, codeColor, linkColor)
                        }
                    }
                } else {
                    appendInlineMarkdown(label, codeColor, linkColor)
                }
            }
            groups[9] != null -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                appendInlineMarkdown(groups[9]!!.value, codeColor, linkColor)
            }
            groups[10] != null -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                appendInlineMarkdown(groups[10]!!.value, codeColor, linkColor)
            }
            groups[11] != null -> appendAutoLink(groups[11]!!.value, linkColor)
        }
        cursor = match.range.last + 1
    }
    append(text.substring(cursor))
}

private fun AnnotatedString.Builder.appendAutoLink(raw: String, linkColor: Color) {
    var url = raw
    var trailing = ""
    while (url.isNotEmpty() && url.last() in ".,;:!?") {
        trailing = url.last() + trailing
        url = url.dropLast(1)
    }
    if (url.length > "https://".length) {
        withLink(LinkAnnotation.Url(url)) {
            withStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)) {
                append(url)
            }
        }
        append(trailing)
    } else {
        append(raw)
    }
}

private fun highlightedCode(code: String, palette: CodePalette): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    CODE_TOKEN_REGEX.findAll(code).forEach { match ->
        append(code.substring(cursor, match.range.first))
        val color = when {
            match.groups[1] != null -> palette.comment
            match.groups[2] != null -> palette.string
            match.groups[3] != null -> palette.keyword
            else -> palette.number
        }
        withStyle(SpanStyle(color = color)) { append(match.value) }
        cursor = match.range.last + 1
    }
    append(code.substring(cursor))
}

private data class CodePalette(
    val comment: Color,
    val string: Color,
    val keyword: Color,
    val number: Color,
)

private val DarkCodePalette = CodePalette(
    comment = Color(0xFF7DA5D8),
    string = Color(0xFFCE9178),
    keyword = Color(0xFFC586C0),
    number = Color(0xFFB5CEA8),
)

private val LightCodePalette = CodePalette(
    comment = Color(0xFF4F6478),
    string = Color(0xFF9A4220),
    keyword = Color(0xFF71359A),
    number = Color(0xFF1F693C),
)

private fun String.leadingIndent(): Int = takeWhile { it == ' ' || it == '\t' }
    .sumOf { if (it == '\t') 4 else 1 }

private fun isListItem(line: String): Boolean {
    val trimmed = line.trimStart()
    return BULLET_REGEX.matches(trimmed) || ORDERED_REGEX.matches(trimmed)
}

private fun isTableHeader(line: String, separator: String): Boolean {
    if ('|' !in line || '|' !in separator) return false
    val header = splitTableRow(line) ?: return false
    val divider = splitTableRow(separator) ?: return false
    return header.isNotEmpty() && divider.all { SEPARATOR_CELL_REGEX.matches(it.trim()) }
}

private fun splitTableRow(line: String): List<String>? {
    var value = line.trim()
    if ('|' !in value) return null
    if (value.startsWith("|")) value = value.drop(1)
    if (value.endsWith("|") && !value.endsWith("\\|")) value = value.dropLast(1)
    val cells = mutableListOf<String>()
    val current = StringBuilder()
    var index = 0
    while (index < value.length) {
        val char = value[index]
        if (char == '\\' && index + 1 < value.length && value[index + 1] == '|') {
            current.append('|')
            index += 2
            continue
        }
        if (char == '|') {
            cells += current.toString().trim()
            current.clear()
        } else {
            current.append(char)
        }
        index++
    }
    cells += current.toString().trim()
    return cells.takeIf { it.size >= 2 }
}

private const val MAX_LIST_DEPTH = 6

private val HEADING_REGEX = Regex("^(#{1,6})\\s+(.+)$")
private val BULLET_REGEX = Regex("^[-*+]\\s+(.+)$")
private val ORDERED_REGEX = Regex("^\\d+[.)]\\s+(.+)$")
private val DIVIDER_REGEX = Regex("^\\s{0,3}(?:(\\*\\s*){3,}|(-\\s*){3,}|(_\\s*){3,})$")
private val SEPARATOR_CELL_REGEX = Regex("^:?-{1,}:?$")
private val INLINE_REGEX = Regex(
    """\*\*\*(?=\S)(.+?)(?<=\S)\*\*\*""" +
        """|___(?=\S)(.+?)(?<=\S)___""" +
        """|\*\*(?=\S)(.+?)(?<=\S)\*\*""" +
        """|__(?=\S)(.+?)(?<=\S)__""" +
        """|~~(?=\S)(.+?)(?<=\S)~~""" +
        """|`([^`\n]+)`""" +
        """|!?\[([^\]\n]+)\]\(([^)\s]+)\)""" +
        """|(?<!\*)\*(?![\s*])([^*\n]+?)(?<!\s)\*(?!\*)""" +
        """|(?<![A-Za-z0-9_])_(?![\s_])([^_\n]+?)(?<!\s)_(?![A-Za-z0-9_])""" +
        """|(https?://[^\s<>()\[\]]+)""",
)
private val CODE_TOKEN_REGEX = Regex(
    "(//[^\\n]*|/\\*[\\s\\S]*?\\*/|#[^\\n]*)|(\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*')|\\b(class|fun|val|var|if|else|when|for|while|return|import|package|data|sealed|interface|object|private|public|internal|override|suspend|true|false|null|def|function|const|let|async|await|from|export|extends|new|try|catch|finally|throw|throws)\\b|\\b(\\d+(?:\\.\\d+)?)\\b",
)
