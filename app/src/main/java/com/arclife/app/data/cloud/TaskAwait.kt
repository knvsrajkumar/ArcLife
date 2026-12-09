package com.arclife.app.data.cloud

import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Suspends until a Play-services [Task] finishes (no extra coroutines-play-services library needed). */
suspend fun <T> Task<T>.await(): T {
    if (isComplete) {
        val e = exception
        if (e != null) throw e
        if (isCanceled) throw kotlinx.coroutines.CancellationException("Task was cancelled")
        @Suppress("UNCHECKED_CAST")
        return result as T
    }
    return suspendCancellableCoroutine { cont ->
        addOnCompleteListener { t ->
            val e = t.exception
            when {
                e != null -> cont.resumeWithException(e)
                t.isCanceled -> cont.cancel()
                else -> {
                    @Suppress("UNCHECKED_CAST")
                    cont.resume(t.result as T)
                }
            }
        }
    }
}
