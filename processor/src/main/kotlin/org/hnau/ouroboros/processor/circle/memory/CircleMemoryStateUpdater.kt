package org.hnau.ouroboros.processor.circle.memory

interface CircleMemoryStateUpdater {

    fun <R> updateCircleMemoryState(
        update: (CircleMemoryState) -> Pair<CircleMemoryState, R>,
    ): R
}