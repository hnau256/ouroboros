package org.hnau.bagent.ui.lib

import kotlinx.coroutines.CancellationException

suspend inline fun <T> catchingResult(
    crossinline block: suspend () -> T,
): Result<T> = try {
    Result.success(block())
} catch (exception: CancellationException) {
    throw exception
} catch (exception: Throwable) {
    Result.failure(exception)
}
