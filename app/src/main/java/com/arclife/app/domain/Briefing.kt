package com.arclife.app.domain

/** ARC's 2-line morning plan, built on the phone (works offline; pure, unit tested). */
object Briefing {
    fun plan(blocks: List<Pair<Int, String>>, waterTargetMl: Int, firstName: String?): Pair<String, String> {
        val hi = if (firstName.isNullOrBlank()) "Good morning!" else "Good morning, $firstName!"
        val line1 = when {
            blocks.isEmpty() -> "$hi No timetable today: pick one goal and start small."
            blocks.size == 1 -> "$hi Today: ${TimeParser.format(blocks[0].first)} ${blocks[0].second}."
            else -> "$hi Today: " + blocks.take(3).joinToString(", ") { "${TimeParser.format(it.first)} ${it.second}" } +
                (if (blocks.size > 3) " +${blocks.size - 3} more." else ".")
        }
        val glasses = (waterTargetMl / 250).coerceAtLeast(1)
        val line2 = "Aim for $glasses glasses of water (${waterTargetMl} ml), log meals and move for 30 min."
        return line1 to line2
    }
}
