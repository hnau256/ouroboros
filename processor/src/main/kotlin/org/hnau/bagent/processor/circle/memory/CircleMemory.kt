package org.hnau.bagent.processor.circle.memory

import org.hnau.bagent.db.ToolId
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.memory.MemoryRecord
import org.hnau.bagent.dto.memory.MemoryRecordAge
import org.hnau.bagent.dto.memory.MemoryRecordAgeValues
import org.hnau.bagent.processor.circle.tool.ToolInfo
import org.hnau.bagent.processor.memory.dto.MemoryRecordId
import org.hnau.bagent.processor.memory.dto.markDown
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.Mutable

class CircleMemory(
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
    interface Dependencies {

        val strings: Strings

        fun deferredChanges(
            strings: CircleMemoryDeferredChanges.Strings,
        ): CircleMemoryDeferredChanges.Dependencies

        fun tools(
            circleMemoryStateUpdater: CircleMemoryStateUpdater,
            strings: CircleMemoryTools.Strings,
        ): CircleMemoryTools.Dependencies
    }

    data class Strings(
        val stateDescription: (old: CircleMemoryState, new: CircleMemoryState) -> MarkDown = { old, new ->
            MarkDown(
                buildString {
                    old.forEach { record ->
                        appendLine("${record.key.markDown.text} ${record.value.value.content}")
                    }
                    appendLine()
                    appendLine("New events:")
                    new.forEach { record ->
                        appendLine("${record.key.markDown.text} ${record.value.value.content}")
                    }
                }
            )
        },
        val deferredChanges: CircleMemoryDeferredChanges.Strings = CircleMemoryDeferredChanges.Strings(),
        val tools: CircleMemoryTools.Strings = CircleMemoryTools.Strings(),
    )

    val deferredChanges = CircleMemoryDeferredChanges(
        dependencies = dependencies.deferredChanges(
            strings = dependencies.strings.deferredChanges,
        ),
        initialState = initialState,
        getCurrentState = { state.value },
        applyMemoryUpdates = {
            updateMemory(
                MemoryRecordAge.entries.flatMap { initialRecords[it] },
                state.value.map { it.value.value },
            )
        }
    )

    val tools: List<KeyValue<ToolId, ToolInfo<*, *>>> = CircleMemoryTools.create(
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
            strings = dependencies.strings.tools,
        )
    )

    val stateDescription: MarkDown = initialState
        .partition { record -> record.value.age == MemoryRecordAge.New }
        .let { (val newRecords = first, val oldRecords = second) ->
            dependencies.strings.stateDescription(oldRecords, newRecords)
        }
}
