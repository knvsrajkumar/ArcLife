package com.arclife.app.domain

/**
 * Tiny Markdown reader for chat replies: headings, bullet / numbered lists, fenced code
 * blocks, and inline **bold**, *italic* and `code`. Pure Kotlin so it is unit-tested.
 */
object MarkdownLite {
    sealed interface Block {
        data class Para(val spans: List<Span>) : Block
        data class Heading(val level: Int, val spans: List<Span>) : Block
        data class Bullet(val marker: String, val indent: Int, val spans: List<Span>) : Block
        data class Code(val language: String, val text: String) : Block
        data object Gap : Block
    }

    enum class Style { PLAIN, BOLD, ITALIC, CODE, BOLD_ITALIC }

    data class Span(val text: String, val style: Style)

    private val numbered = Regex("^(\\d{1,3})[.)]\\s+(.*)$")

    fun parse(src: String): List<Block> {
        val out = ArrayList<Block>()
        val lines = src.replace("\r\n", "\n").split('\n')
        var i = 0
        while (i < lines.size) {
            val raw = lines[i]
            val line = raw.trimEnd()
            val trimmed = line.trimStart()
            when {
                trimmed.startsWith("```") -> {
                    val lang = trimmed.removePrefix("```").trim()
                    val body = StringBuilder()
                    i++
                    while (i < lines.size && !lines[i].trimStart().startsWith("```")) {
                        if (body.isNotEmpty()) body.append('\n')
                        body.append(lines[i])
                        i++
                    }
                    out += Block.Code(lang, body.toString())
                }
                trimmed.isEmpty() -> if (out.isNotEmpty() && out.last() != Block.Gap) out += Block.Gap
                trimmed.startsWith("#") -> {
                    val level = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 6)
                    out += Block.Heading(level, inline(trimmed.drop(level).trim()))
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                    val indent = ((line.length - trimmed.length) / 2).coerceIn(0, 3)
                    out += Block.Bullet("•", indent, inline(trimmed.drop(2).trim()))
                }
                numbered.matches(trimmed) -> {
                    val m = numbered.find(trimmed)!!
                    val indent = ((line.length - trimmed.length) / 2).coerceIn(0, 3)
                    out += Block.Bullet(m.groupValues[1] + ".", indent, inline(m.groupValues[2]))
                }
                trimmed == "---" || trimmed == "***" -> if (out.isNotEmpty() && out.last() != Block.Gap) out += Block.Gap
                else -> out += Block.Para(inline(trimmed))
            }
            i++
        }
        while (out.lastOrNull() == Block.Gap) out.removeAt(out.size - 1)
        return out
    }

    /** Splits a line into styled spans. Unclosed markers are kept as plain text. */
    fun inline(text: String): List<Span> {
        val spans = ArrayList<Span>()
        val plain = StringBuilder()
        fun flush() {
            if (plain.isNotEmpty()) {
                spans += Span(plain.toString(), Style.PLAIN)
                plain.clear()
            }
        }
        var i = 0
        while (i < text.length) {
            val c = text[i]
            val marker = when {
                text.startsWith("***", i) -> "***"
                text.startsWith("**", i) -> "**"
                c == '`' -> "`"
                c == '*' && i + 1 < text.length && text[i + 1] != ' ' -> "*"
                text.startsWith("__", i) -> "__"
                else -> null
            }
            if (marker != null) {
                val end = text.indexOf(marker, i + marker.length)
                if (end >= 0) {
                    val inner = text.substring(i + marker.length, end)
                    if (inner.isNotEmpty()) {
                        flush()
                        spans += Span(
                            inner,
                            when (marker) {
                                "***" -> Style.BOLD_ITALIC
                                "**", "__" -> Style.BOLD
                                "`" -> Style.CODE
                                else -> Style.ITALIC
                            }
                        )
                        i = end + marker.length
                        continue
                    }
                }
            }
            plain.append(c)
            i++
        }
        flush()
        return spans
    }
}
