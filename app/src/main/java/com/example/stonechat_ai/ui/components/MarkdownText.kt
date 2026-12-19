package com.example.stonechat_ai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.ui.graphics.Color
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
    data class BulletList(val items: List<String>, val ordered: Boolean) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
}

internal fun parseMarkdown(markdown: String): List<MarkdownBlock> {
    val lines = markdown.replace("\r\n", "\n").split('\n')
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
            HEADING_REGEX.matches(line) -> {
                flushParagraph()
                val match = HEADING_REGEX.find(line)!!
                blocks += MarkdownBlock.Heading(match.groupValues[1].length, match.groupValues[2])
            }
            BULLET_REGEX.matches(line) || ORDERED_REGEX.matches(line) -> {
                flushParagraph()
                val ordered = ORDERED_REGEX.matches(line)
                val regex = if (ordered) ORDERED_REGEX else BULLET_REGEX
                val items = mutableListOf<String>()
                while (index < lines.size && regex.matches(lines[index])) {
                    items += regex.find(lines[index])!!.groupValues[1]
                    index++
                }
                index--
                blocks += MarkdownBlock.BulletList(items, ordered)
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
                )
                is MarkdownBlock.BulletList -> Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    block.items.forEachIndexed { index, item ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (block.ordered) "${index + 1}." else "•", fontWeight = FontWeight.SemiBold)
                            Text(inlineMarkdown(item), modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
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
                highlightedCode(block.code),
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
        buildAnnotatedString {
            var cursor = 0
            INLINE_REGEX.findAll(text).forEach { match ->
                append(text.substring(cursor, match.range.first))
                val token = match.value
                when {
                    token.startsWith("**") || token.startsWith("__") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(token.drop(2).dropLast(2))
                    }
                    token.startsWith("`") -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = codeColor)) {
                        append(token.drop(1).dropLast(1))
                    }
                    token.startsWith("[") -> {
                        val label = token.substringBefore("](").drop(1)
                        val url = token.substringAfter("](").dropLast(1)
                        withLink(LinkAnnotation.Url(url)) {
                            withStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)) { append(label) }
                        }
                    }
                    else -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(token.drop(1).dropLast(1)) }
                }
                cursor = match.range.last + 1
            }
            append(text.substring(cursor))
        }
    }
}

private fun highlightedCode(code: String): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    CODE_TOKEN_REGEX.findAll(code).forEach { match ->
        append(code.substring(cursor, match.range.first))
        val color = when {
            match.groups[1] != null -> Color(0xFF7DA5D8)
            match.groups[2] != null -> Color(0xFFCE9178)
            match.groups[3] != null -> Color(0xFFC586C0)
            else -> Color(0xFFB5CEA8)
        }
        withStyle(SpanStyle(color = color)) { append(match.value) }
        cursor = match.range.last + 1
    }
    append(code.substring(cursor))
}

private val HEADING_REGEX = Regex("^(#{1,6})\\s+(.+)$")
private val BULLET_REGEX = Regex("^\\s*[-*+]\\s+(.+)$")
private val ORDERED_REGEX = Regex("^\\s*\\d+[.)]\\s+(.+)$")
private val INLINE_REGEX = Regex("\\*\\*[^*]+\\*\\*|__[^_]+__|`[^`]+`|\\[[^]]+\\]\\([^)]+\\)|\\*[^*\\n]+\\*")
private val CODE_TOKEN_REGEX = Regex(
    "(//[^\\n]*|/\\*[\\s\\S]*?\\*/|#[^\\n]*)|(\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*')|\\b(class|fun|val|var|if|else|when|for|while|return|import|package|data|sealed|interface|object|private|public|internal|override|suspend|true|false|null|def|function|const|let|async|await|from|export|extends|new|try|catch|finally|throw|throws)\\b|\\b(\\d+(?:\\.\\d+)?)\\b",
)
