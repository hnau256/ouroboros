package org.hnau.ouroboros.processor.impl.circle.memory

internal interface CircleMemoryStateUpdater {

    fun <R> updateCircleMemoryState(
        update: (CircleMemoryState) -> Pair<CircleMemoryState, R>,
    ): R
}