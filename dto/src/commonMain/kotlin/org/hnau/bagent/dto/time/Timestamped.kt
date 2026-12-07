package org.hnau.bagent.dto.time

import kotlin.time.Instant

data class Timestamped<out T>(
    val timestamp: Instant,
    val value: T,
)

inline fun <T, R> Timestamped<T>.map(
    transform: (T) -> R,
): Timestamped<R> = Timestamped(
    timestamp = timestamp,
    value = transform(value),
)
