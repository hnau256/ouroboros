package org.hnau.ouroboros.processor.api.utils

import arrow.core.fold
import org.hnau.commons.kotlin.Timestamped
import org.hnau.commons.kotlin.foldBoolean
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

fun <T> List<Timestamped<T>>.toTimestampedMap(): Map<Instant, T> = fold(
    initial = emptyMap(),
) { acc, (val timestamp, val value) ->
    acc.plusOrIncrease(timestamp, value)
}

fun <T> Map<Instant, T>.plusOrIncrease(
    other: Map<Instant, T>,
): Map<Instant, T> = other.fold(
    initial = this,
) { acc, (val timestamp = key, val value) ->
    acc.plusOrIncrease(
        timestamp = timestamp,
        value = value,
    )
}

private fun <T> Map<Instant, T>.plusOrIncrease(
    timestamp: Instant,
    value: T,
): Map<Instant, T> {
    val uniqueTimestamp = timestamp
        .uniqueOrIncreased(keys)
    val newItem = uniqueTimestamp to value
    return this + newItem
}

private fun Instant.uniqueOrIncreased(
    other: Set<Instant>,
): Instant = other
    .contains(
        this
    )
    .foldBoolean(
        ifFalse = { this },
        ifTrue = {
            this
                .plus(1.milliseconds)
                .uniqueOrIncreased(other)
        }
    )