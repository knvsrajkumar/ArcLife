package com.arclife.app.domain

/**
 * Read-only copy of the server's model list (functions/src/models.ts is the one that counts).
 * Keep both in the same order when you edit them. The first entry of each list is the default;
 * the server falls back to the next one when a model is not available on Groq.
 */
object AiModels {
    val CHAT = listOf(
        "llama-3.3-70b-versatile",
        "openai/gpt-oss-120b",
        "openai/gpt-oss-20b",
        "llama-3.1-8b-instant",
        "qwen/qwen3-32b",
        "moonshotai/kimi-k2-instruct"
    )
    val VISION = listOf(
        "meta-llama/llama-4-maverick-17b-128e-instruct",
        "meta-llama/llama-4-scout-17b-16e-instruct"
    )
    val SEARCH = listOf("groq/compound", "groq/compound-mini")

    /** Same rule as the server: first configured model that is available; the default when unknown. */
    fun pick(list: List<String>, available: Set<String>?): String =
        if (available.isNullOrEmpty()) list.first() else list.firstOrNull { it in available } ?: list.first()
}
