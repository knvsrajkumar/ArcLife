package com.arclife.app.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Runs only the last submitted block, [delayMs] after the latest call (search-as-you-type).
 * Earlier pending blocks are cancelled.
 */
class Debouncer(private val scope: CoroutineScope, private val delayMs: Long) {
    private var job: Job? = null

    fun submit(block: suspend () -> Unit) {
        job?.cancel()
        job = scope.launch {
            delay(delayMs)
            block()
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
    }

    companion object {
        /** Font search debounce. */
        const val FONT_SEARCH_MS = 200L
    }
}
