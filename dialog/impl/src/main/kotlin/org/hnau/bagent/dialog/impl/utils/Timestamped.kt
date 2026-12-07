package org.hnau.bagent.dialog.impl.utils

import arrow.core.NonEmptyList
import arrow.core.nonEmptyListOf
import org.hnau.commons.kotlin.foldNullable
import kotlin.time.Clock
import kotlin.time.Duration.Companion.microseconds
import kotlin.time.Instant

internal data class Timestamped<out T>(
    val timestamp: Instant,
    val value: T,
)

internal inline fun <T, R> Timestamped<T>.map(
    transform: (T) -> R,
): Timestamped<R> = Timestamped(
    timestamp = timestamp,
    value = transform(value),
)

internal fun <T> NonEmptyList<T>.timestamped(
    after: Instant?,
): NonEmptyList<Timestamped<T>> = tail.fold(
    nonEmptyListOf(
        Timestamped(
            timestamp = nextTimestamp(after),
            value = head,
        )
    )
) { added, value ->
    added + Timestamped(
        timestamp = nextTimestamp(added.last().timestamp),
        value = value,
    )
}

internal val Instant.epochMicroseconds: Long
    get() = epochSeconds * 1_000_000 + nanosecondsOfSecond / 1_000

internal fun instantFromEpochMicroseconds(
    epochMicroseconds: Long,
): Instant = Instant.fromEpochSeconds(
    epochSeconds = Math.floorDiv(epochMicroseconds, 1_000_000),
    nanosecondAdjustment = Math.floorMod(epochMicroseconds, 1_000_000) * 1_000,
)

internal fun nextTimestamp(
    after: Instant?,
): Instant {
    val now = instantFromEpochMicroseconds(Clock.System.now().epochMicroseconds)
    return after.foldNullable(
        ifNull = { now },
        ifNotNull = { after -> maxOf(now, after + 1.microseconds) },
    )
}
