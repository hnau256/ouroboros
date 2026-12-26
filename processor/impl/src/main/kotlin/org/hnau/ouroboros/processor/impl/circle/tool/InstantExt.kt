package org.hnau.ouroboros.processor.impl.circle.tool

import kotlinx.coroutines.delay
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

internal suspend fun Instant.await() {
    val target = this@await
    val clock = Clock.System
    while (true) {
        val delta = target - clock.now()
        if (!delta.isPositive()) {
            return
        }
        val deltaOrShort = maxOf(delta, 1.seconds)
        delay(deltaOrShort)
    }
}