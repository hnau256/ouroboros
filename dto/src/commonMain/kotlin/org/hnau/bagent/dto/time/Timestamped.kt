package org.hnau.bagent.dto.time

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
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
