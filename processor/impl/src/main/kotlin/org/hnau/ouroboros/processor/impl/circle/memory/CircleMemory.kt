package org.hnau.ouroboros.processor.impl.circle.memory

import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.Mutable
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.api.memory.MemoryRecord
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.impl.asciikey.AsciiKeyAllocator
import org.hnau.ouroboros.processor.impl.changes.ReviewedAndNot
import org.hnau.ouroboros.processor.impl.circle.tool.ToolInfo

internal class CircleMemory internal constructor(
    private val initialRecords: List<MemoryRecord>,
    private val asciiKeyAllocator: AsciiKeyAllocator,
    dependencies: Dependencies,
    updateMemory: suspend (records: List<MemoryRecord>) -> Unit,
) {

    private val initialState: CircleMemoryState = initialRecords
        .map { record ->
            KeyValue(
                key = asciiKeyAllocator.next(),
                value = record,
            )
        }

    private val state: Mutable<ReviewedAndNot<CircleMemoryState>> = Mutable(
        value = ReviewedAndNot(
            reviewed = initialState,
            notReviewed = initialState,
        ),
    )

    @Pipe
    internal interface Dependencies {

        fun tools(
            circleMemoryStateUpdater: CircleMemoryStateUpdater,
        ): CircleMemoryTools.Dependencies
    }

    internal val deferredChanges = CircleMemoryDeferredChanges(
        getState = { state.value },
        markReviewed = {
            state.value = state.value.copy(
                reviewed = state.value.notReviewed,
            )
        },
        applyMemoryUpdates = {
            updateMemory(
                state
                    .value
                    .notReviewed
                    .map { record -> record.value },
            )
        }
    )

    internal val tools: List<KeyValue<ToolId, ToolInfo<*, *>>> = CircleMemoryTools.create(
        dependencies = dependencies.tools(
            circleMemoryStateUpdater = object : CircleMemoryStateUpdater {

                override fun <R> updateCircleMemoryState(
                    update: (CircleMemoryState) -> Pair<CircleMemoryState, R>,
                ): R {
                    (val newState = first, val result = second) = update(state.value.notReviewed)
                    state.value = state.value.copy(
                        notReviewed = newState,
                    )
                    return result
                }

            },
        ),
        asciiKeyAllocator = asciiKeyAllocator,
    )

    internal val stateDescription: MarkDown = initialState
        .joinToString(separator = "\n") { record ->
            "${record.key.code} ${record.value.content}"
        }
        .let(::MarkDown)
}