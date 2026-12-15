package org.hnau.bagent.processor.circle.memory

interface CircleMemoryStateUpdater {

    fun <R> updateCircleMemoryState(
        update: (CircleMemoryState) -> Pair<CircleMemoryState, R>,
    ): R
}