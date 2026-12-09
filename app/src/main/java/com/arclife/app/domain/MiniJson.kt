package com.arclife.app.domain

/**
 * Minimal JSON reader for AI replies. org.json is stubbed in JVM unit tests, so the
 * validation code that must be tested uses this instead.
 * Values come back as Map<String, Any?>, List<Any?>, String, Double, Boolean or null.
 */
object MiniJson {
    class ParseException(message: String) : Exception(message)

    fun parse(text: String): Any? {
        val p = Parser(text)
        p.ws()
        val v = p.value()
        p.ws()
        if (p.i != text.length) throw ParseException("Unexpected text after JSON at ${p.i}")
        return v
    }

    /** First complete JSON object inside [text]; models sometimes wrap JSON in prose or ``` fences. */
    @Suppress("UNCHECKED_CAST")
    fun extractObject(text: String): Map<String, Any?>? {
        var start = text.indexOf('{')
        while (start >= 0) {
            val end = matchingBrace(text, start)
            if (end > start) {
                try {
                    (parse(text.substring(start, end + 1)) as? Map<String, Any?>)?.let { return it }
                } catch (e: ParseException) {
                    // try the next '{'
                }
            }
            start = text.indexOf('{', start + 1)
        }
        return null
    }

    private fun matchingBrace(s: String, from: Int): Int {
        var depth = 0
        var inStr = false
        var esc = false
        for (k in from until s.length) {
            val ch = s[k]
            if (inStr) {
                when {
                    esc -> esc = false
                    ch == '\\' -> esc = true
                    ch == '"' -> inStr = false
                }
                continue
            }
            when (ch) {
                '"' -> inStr = true
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return k
                }
            }
        }
        return -1
    }

    private class Parser(val s: String) {
        var i = 0

        fun ws() {
            while (i < s.length && s[i].isWhitespace()) i++
        }

        fun value(): Any? {
            ws()
            if (i >= s.length) throw ParseException("Unexpected end of JSON")
            val ch = s[i]
            return when {
                ch == '{' -> obj()
                ch == '[' -> arr()
                ch == '"' -> str()
                ch == 't' -> lit("true", true)
                ch == 'f' -> lit("false", false)
                ch == 'n' -> lit("null", null)
                ch == '-' || ch.isDigit() -> num()
                else -> throw ParseException("Unexpected '$ch' at $i")
            }
        }

        private fun lit(word: String, v: Any?): Any? {
            if (!s.startsWith(word, i)) throw ParseException("Bad literal at $i")
            i += word.length
            return v
        }

        private fun num(): Double {
            val st = i
            if (s[i] == '-') i++
            while (i < s.length && (s[i].isDigit() || s[i] == '.' || s[i] == 'e' || s[i] == 'E' || s[i] == '+' || s[i] == '-')) i++
            return s.substring(st, i).toDoubleOrNull() ?: throw ParseException("Bad number at $st")
        }

        fun str(): String {
            i++ // opening quote
            val sb = StringBuilder()
            while (true) {
                if (i >= s.length) throw ParseException("Unterminated string")
                val ch = s[i++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (i >= s.length) throw ParseException("Bad escape")
                        when (val e = s[i++]) {
                            'n' -> sb.append('\n')
                            't' -> sb.append('\t')
                            'r' -> sb.append('\r')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'u' -> {
                                if (i + 4 > s.length) throw ParseException("Bad unicode escape")
                                val code = s.substring(i, i + 4).toIntOrNull(16) ?: throw ParseException("Bad unicode escape")
                                sb.append(code.toChar())
                                i += 4
                            }
                            else -> sb.append(e)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
        }

        private fun obj(): Map<String, Any?> {
            i++ // {
            val out = LinkedHashMap<String, Any?>()
            ws()
            if (i < s.length && s[i] == '}') { i++; return out }
            while (true) {
                ws()
                if (i >= s.length || s[i] != '"') throw ParseException("Expected key at $i")
                val key = str()
                ws()
                if (i >= s.length || s[i] != ':') throw ParseException("Expected ':' at $i")
                i++
                out[key] = value()
                ws()
                if (i >= s.length) throw ParseException("Unterminated object")
                when (s[i++]) {
                    ',' -> continue
                    '}' -> return out
                    else -> throw ParseException("Expected ',' or '}' at ${i - 1}")
                }
            }
        }

        private fun arr(): List<Any?> {
            i++ // [
            val out = ArrayList<Any?>()
            ws()
            if (i < s.length && s[i] == ']') { i++; return out }
            while (true) {
                out.add(value())
                ws()
                if (i >= s.length) throw ParseException("Unterminated array")
                when (s[i++]) {
                    ',' -> continue
                    ']' -> return out
                    else -> throw ParseException("Expected ',' or ']' at ${i - 1}")
                }
            }
        }
    }
}

/** Small typed helpers for reading MiniJson maps. */
fun Map<String, Any?>.str(key: String): String? = (this[key] as? String)?.trim()?.takeIf { it.isNotEmpty() }
fun Map<String, Any?>.num(key: String): Double? = when (val v = this[key]) {
    is Double -> v.takeIf { !it.isNaN() && !it.isInfinite() }
    is String -> v.trim().replace(',', '.').toDoubleOrNull()
    else -> null
}
@Suppress("UNCHECKED_CAST")
fun Map<String, Any?>.obj(key: String): Map<String, Any?>? = this[key] as? Map<String, Any?>
@Suppress("UNCHECKED_CAST")
fun Map<String, Any?>.list(key: String): List<Any?>? = this[key] as? List<Any?>
