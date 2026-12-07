package org.hnau.bagent.dialog.impl.utils

import kotlin.time.Clock
import kotlin.time.Duration.Companion.microseconds
import kotlin.time.Instant

internal data class TimedMessage(
    val timestamp: Instant,
    val message: DBMessage,
)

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
    return after
        ?.let { after -> maxOf(now, after + 1.microseconds) }
        ?: now
}
