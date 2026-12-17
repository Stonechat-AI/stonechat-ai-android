package com.example.stonechat_ai.ui.components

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

        assertEquals(MarkdownBlock.BulletList(listOf("one", "two"), false), unordered[0])
        assertEquals(MarkdownBlock.BulletList(listOf("first", "second"), true), unordered[1])
    }

    @Test
    fun `handles unclosed fences and quotes safely`() {
        val blocks = parseMarkdown("> source\n> continued\n```text\nunfinished")

        assertTrue(blocks[0] is MarkdownBlock.Quote)
        assertEquals("unfinished", (blocks[1] as MarkdownBlock.Code).code)
    }
}
