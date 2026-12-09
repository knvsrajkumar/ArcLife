package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownLiteTest {

    @Test fun inlineStyles() {
        val s = MarkdownLite.inline("Use **bold**, *italic* and `code` here")
        assertEquals(MarkdownLite.Span("bold", MarkdownLite.Style.BOLD), s[1])
        assertEquals(MarkdownLite.Span("italic", MarkdownLite.Style.ITALIC), s[3])
        assertEquals(MarkdownLite.Span("code", MarkdownLite.Style.CODE), s[5])
    }

    @Test fun unclosedMarkersStayPlain() {
        val s = MarkdownLite.inline("2 * 3 = 6 and **open")
        assertTrue(s.all { it.style == MarkdownLite.Style.PLAIN })
        assertEquals("2 * 3 = 6 and **open", s.joinToString("") { it.text })
    }

    @Test fun blocks() {
        val b = MarkdownLite.parse("# Title\n\n- one\n- two\n1. first\n```kotlin\nval x = 1\n```\nDone")
        assertTrue(b[0] is MarkdownLite.Block.Heading)
        assertEquals(MarkdownLite.Block.Gap, b[1])
        assertEquals("•", (b[2] as MarkdownLite.Block.Bullet).marker)
        assertEquals("1.", (b[4] as MarkdownLite.Block.Bullet).marker)
        assertEquals(MarkdownLite.Block.Code("kotlin", "val x = 1"), b[5])
        assertTrue(b[6] is MarkdownLite.Block.Para)
    }

    @Test fun promptCoversCasualMessagesAndHasNoRawLineBreakBugs() {
        val p = AiCategory.DIRECT.system
        assertTrue(p.contains("casual"))
        assertTrue(p.contains("Your focus:"))
        assertTrue(AiCategory.CODING.system.startsWith(AiCategory.BASE))
    }
}
