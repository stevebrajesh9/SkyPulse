package com.skypulse.flighttracker.core.config

import kotlin.coroutines.cancellation.CancellationException

/**
 * Cancellation-safe replacement for [runCatching] inside `suspend` functions and coroutine blocks.
 * Always rethrows [CancellationException] so structured concurrency cancellation is never swallowed.
 */
inline fun <T> suspendRunCatching(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (c: CancellationException) {
    throw c
} catch (t: Throwable) {
    Result.failure(t)
}
