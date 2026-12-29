package org.hnau.ouroboros.processor.impl.circle.memory

import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.Mutable
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.api.memory.MemoryRecord
import org.hnau.ouroboros.processor.api.memory.MemoryRecordAge
import org.hnau.ouroboros.processor.api.memory.MemoryRecordAgeValues
import org.hnau.ouroboros.processor.impl.circle.tool.ToolInfo
import org.hnau.ouroboros.processor.impl.memory.dto.MemoryRecordId
import org.hnau.ouroboros.processor.impl.memory.dto.markDown

internal class CircleMemory internal constructor(
    private val initialRecords: MemoryRecordAgeValues<List<MemoryRecord>>,
    dependencies: Dependencies,
    updateMemory: suspend (
        recordsToRemove: List<MemoryRecord>,
        recordsToAddAsOld: List<MemoryRecord>,
    ) -> Unit,
) {

    private val initialState: CircleMemoryState = MemoryRecordAge
        .entries
        .flatMap { age ->
            initialRecords[age].map { record ->
                Aged(
                    age = age,
                    value = record,
                )
            }
        }
        .mapIndexed { index, agedRecord ->
            KeyValue(
                key = MemoryRecordId(index),
                value = agedRecord,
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
                MemoryRecordAge.entries.flatMap { initialRecords[it] },
                state.value.map { it.value.value },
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
        )
    )

    internal val stateDescription: MarkDown = initialState
        .partition { record -> record.value.age == MemoryRecordAge.New }
        .let { (val newRecords = first, val oldRecords = second) ->
            MarkDown(
                buildString {
                    oldRecords.forEach { record ->
                        appendLine("${record.key.markDown.text} ${record.value.value.content}")
                    }
                    appendLine()
                    appendLine("New events (must be processed in this iteration):")
                    newRecords.forEach { record ->
                        appendLine("${record.key.markDown.text} ${record.value.value.content}")
                    }
                }
            )
        }
}
