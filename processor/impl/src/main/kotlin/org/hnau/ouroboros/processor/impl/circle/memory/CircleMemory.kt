package org.hnau.ouroboros.processor.impl.circle.memory

import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.Mutable
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.api.memory.MemoryRecord
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.impl.asciikey.AsciiKeyAllocator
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

    private val state: Mutable<CircleMemoryState> = Mutable(
        value = initialState,
    )

    @Pipe
    internal interface Dependencies {

        fun tools(
            circleMemoryStateUpdater: CircleMemoryStateUpdater,
        ): CircleMemoryTools.Dependencies
    }

    internal val deferredChanges = CircleMemoryDeferredChanges(
        initialState = initialState,
        getCurrentState = { state.value },
        applyMemoryUpdates = {
            updateMemory(
                state
                    .value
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
                    (val newState = first, val result = second) = update(state.value)
                    state.value = newState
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