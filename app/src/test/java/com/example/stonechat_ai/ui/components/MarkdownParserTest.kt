package com.example.stonechat_ai.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {
    @Test
    fun `parses headings paragraphs and inline text without losing content`() {
        val blocks = parseMarkdown("# Hello\n\nA **small** paragraph with `code`.")

        assertEquals(MarkdownBlock.Heading(1, "Hello"), blocks[0])
        assertEquals(MarkdownBlock.Paragraph("A **small** paragraph with `code`."), blocks[1])
    }

    @Test
    fun `preserves fenced code language contents and following text`() {
        val blocks = parseMarkdown("```kotlin\nfun answer() = 42\n```\n\nDone")

        val code = blocks[0] as MarkdownBlock.Code
        assertEquals("kotlin", code.language)
        assertEquals("fun answer() = 42", code.code)
        assertEquals(MarkdownBlock.Paragraph("Done"), blocks[1])
    }

    @Test
    fun `groups ordered and unordered lists`() {
        val unordered = parseMarkdown("- one\n- two\n\n1. first\n2. second")

        assertEquals(
            MarkdownBlock.ListBlock(
                listOf(
                    MarkdownListItem("one"),
                    MarkdownListItem("two"),
                ),
            ),
            unordered[0],
        )
        assertEquals(
            MarkdownBlock.ListBlock(
                listOf(
                    MarkdownListItem("first", ordered = true),
                    MarkdownListItem("second", ordered = true),
                ),
            ),
            unordered[1],
        )
    }

    @Test
    fun `tracks nested list depth and mixed markers`() {
        val blocks = parseMarkdown("1. Parent\n   - Child\n   - Sibling\n2. Next")

        assertEquals(
            MarkdownBlock.ListBlock(
                listOf(
                    MarkdownListItem("Parent", depth = 0, ordered = true),
                    MarkdownListItem("Child", depth = 1),
                    MarkdownListItem("Sibling", depth = 1),
                    MarkdownListItem("Next", depth = 0, ordered = true),
                ),
            ),
            blocks.single(),
        )
    }

    @Test
    fun `parses tables with escaped pipes and uneven rows`() {
        val blocks = parseMarkdown(
            "| Feature | Included | Notes |\n" +
                "| --- | :---: | ---: |\n" +
                "| Pipe | Yes \\| escaped |\n" +
                "| Extra | A | B | C |",
        )

        assertEquals(
            MarkdownBlock.Table(
                headers = listOf("Feature", "Included", "Notes"),
                rows = listOf(
                    listOf("Pipe", "Yes | escaped", ""),
                    listOf("Extra", "A", "B"),
                ),
            ),
            blocks.single(),
        )
    }

    @Test
    fun `parses horizontal rules separately from paragraphs`() {
        val blocks = parseMarkdown("Above\n\n---\n\nBelow\n\n***")

        assertEquals(
            listOf(
                MarkdownBlock.Paragraph("Above"),
                MarkdownBlock.Divider,
                MarkdownBlock.Paragraph("Below"),
                MarkdownBlock.Divider,
            ),
            blocks,
        )
    }

    @Test
    fun `parses bold italic strikethrough links and autolinks`() {
        val markdown = "***both*** ~~gone~~ [guide](https://example.com) https://example.org/path."
        val rendered = buildInlineMarkdown(markdown, Color.Blue, Color.Red)

        assertEquals("both gone guide https://example.org/path.", rendered.text)
        val styles = rendered.spanStyles.map { it.item }
        assertTrue(styles.any { it.fontWeight == FontWeight.Bold && it.fontStyle == FontStyle.Italic })
        assertTrue(styles.any { it.textDecoration == androidx.compose.ui.text.style.TextDecoration.LineThrough })
        assertEquals(2, rendered.getLinkAnnotations(0, rendered.length).size)
    }

    @Test
    fun `renders markdown image syntax as its label without leaving a bang`() {
        val rendered = buildInlineMarkdown(
            "![Android video](https://example.com/video.png)",
            Color.Blue,
            Color.Red,
        )

        assertEquals("Android video", rendered.text)
        assertEquals(1, rendered.getLinkAnnotations(0, rendered.length).size)
    }

    @Test
    fun `handles unclosed fences and quotes safely`() {
        val blocks = parseMarkdown("> source\n> continued\n```text\nunfinished")

        assertTrue(blocks[0] is MarkdownBlock.Quote)
        assertEquals("unfinished", (blocks[1] as MarkdownBlock.Code).code)
    }
}
