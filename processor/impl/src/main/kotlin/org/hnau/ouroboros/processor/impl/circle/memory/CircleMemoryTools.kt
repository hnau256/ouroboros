package org.hnau.ouroboros.processor.impl.circle.memory

import ai.koog.agents.core.tools.annotations.LLMDescription
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.getOrElse
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.foldNullable
import org.hnau.commons.kotlin.ifNull
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.api.memory.MemoryRecord
import org.hnau.ouroboros.processor.api.memory.MemoryRecordAge
import org.hnau.ouroboros.processor.impl.circle.tool.ToolInfo
import org.hnau.ouroboros.processor.impl.memory.dto.MemoryRecordId
import org.hnau.ouroboros.processor.impl.memory.dto.markDown

internal interface RecordUpdater {

    fun <R> updateRecord(
        id: MemoryRecordId,
        update: (MemoryRecord) -> Pair<MemoryRecord?, R>,
    ): R
}

internal data object CircleMemoryTools {

    @Pipe
    internal interface Dependencies {

        val circleMemoryStateUpdater: CircleMemoryStateUpdater

        fun add(): AddTool.Dependencies

        fun replace(
            recordUpdater: RecordUpdater,
        ): ReplaceTool.Dependencies

        fun delete(
            recordUpdater: RecordUpdater,
        ): DeleteTool.Dependencies
    }

    internal fun create(
        dependencies: CircleMemoryTools.Dependencies,
    ): List<KeyValue<ToolId, ToolInfo<*, *>>> {

        val recordUpdater: RecordUpdater = object : RecordUpdater {

            override fun <R> updateRecord(
                id: MemoryRecordId,
                update: (MemoryRecord) -> Pair<MemoryRecord?, R>,
            ): R = dependencies
                .circleMemoryStateUpdater
                .updateCircleMemoryState { currentState ->
                    (val newState = first, val resultOrNone = second) = currentState
                        .fold<_, Pair<CircleMemoryState, Option<R>>>(
                            initial = emptyList<KeyValue<MemoryRecordId, Aged<MemoryRecord>>>() to None,
                        ) { (val state = first, val resultOrNone = second), idWithRecord ->

                            (val currentId = key, val record = value) = idWithRecord
                            if (resultOrNone.isSome() || id != currentId) {
                                val stateWithRecord = state + idWithRecord
                                return@fold stateWithRecord to resultOrNone
                            }

                            (val updatedRecordOrNull = first, val result = second) = update(record.value)
                            val newState: CircleMemoryState = updatedRecordOrNull.foldNullable(
                                ifNull = { state },
                                ifNotNull = { updatedRecord ->
                                    val newItem = KeyValue(
                                        key = id,
                                        value = Aged(
                                            age = record.age,
                                            value = updatedRecord,
                                        ),
                                    )
                                    state + newItem
                                }
                            )
                            newState to Some(result)
                        }
                    val result = resultOrNone.getOrElse {
                        error("Memory record ${id.markDown.text} is not found.")
                    }
                    newState to result
                }

        }

        return listOf(
            KeyValue(
                key = AddTool.id,
                value = AddTool.create(
                    dependencies = dependencies.add(),
                ),
            ),
            KeyValue(
                key = ReplaceTool.id,
                value = ReplaceTool.create(
                    dependencies = dependencies.replace(
                        recordUpdater = recordUpdater,
                    )
                )
            ),
            KeyValue(
                key = DeleteTool.id,
                value = DeleteTool.create(
                    dependencies = dependencies.delete(
                        recordUpdater = recordUpdater,
                    )
                )
            ),
        )
    }
}

internal data object AddTool {

    @Pipe
    internal interface Dependencies {

        val circleMemoryStateUpdater: CircleMemoryStateUpdater
    }

    @Serializable
    internal data class Argument(
        @LLMDescription("The text content of the new memory record.")
        val content: String,
    )

    internal val id: ToolId = ToolId("memory_add")

    internal fun create(
        dependencies: Dependencies,
    ): ToolInfo<Argument, String> = ToolInfo.create(
        description = "Add a new memory record. Returns the id of the added record.",
    ) { argument ->
        val addedId = dependencies
            .circleMemoryStateUpdater
            .updateCircleMemoryState { current ->
                current
                    .maxOfOrNull { it.key.id }
                    ?.let { it + 1 }
                    .ifNull { 0 }
                    .let(::MemoryRecordId)
                    .let { id ->
                        val newRecord = KeyValue(
                            key = id,
                            value = Aged(
                                age = MemoryRecordAge.Old,
                                value = MemoryRecord(argument.content)
                            )
                        )
                        val newState = current + newRecord
                        newState to id
                    }
            }
        "Memory record added with id ${addedId.markDown.text}."
    }
}

internal data object ReplaceTool {

    @Pipe
    internal interface Dependencies {

        val recordUpdater: RecordUpdater
    }

    @Serializable
    internal data class Argument(
        @LLMDescription(
            "The numeric id of the memory record, shown in brackets in the Memory records section.",
        )
        val id: Int,
        @LLMDescription(
            "The exact substring of the record content to replace. It must occur exactly once in the record.",
        )
        val replaceFrom: String,
        @LLMDescription("The text that replaces replaceFrom.")
        val replaceTo: String,
    )

    internal val id: ToolId = ToolId("memory_replace")

    internal fun create(
        dependencies: Dependencies,
    ): ToolInfo<Argument, String> = ToolInfo.create(
        description = "Replace the only occurrence of a substring in an existing memory record.",
    ) { argument ->

        val replaceFrom = argument.replaceFrom
        if (replaceFrom.isEmpty()) {
            error("Cannot replace an empty substring.")
        }
        if (replaceFrom == argument.replaceTo) {
            error("Cannot replace substring \"$replaceFrom\" with itself.")
        }

        dependencies.recordUpdater.updateRecord(
            id = argument.id.let(::MemoryRecordId),
        ) { recordToUpdate ->

            val oldContent = recordToUpdate.content
            val firstOccurrenceIndex = oldContent.indexOf(replaceFrom)
            if (firstOccurrenceIndex < 0) {
                error("Substring \"$replaceFrom\" is not found in the memory record.")
            }

            val nextOccurrenceIndex = oldContent.indexOf(
                string = replaceFrom,
                startIndex = firstOccurrenceIndex + 1,
            )
            if (nextOccurrenceIndex != -1) {
                error("Substring \"$replaceFrom\" occurs more than once in the memory record.")
            }

            val newContent = oldContent.replaceRange(
                startIndex = firstOccurrenceIndex,
                endIndex = firstOccurrenceIndex + replaceFrom.length,
                replacement = argument.replaceTo,
            )
            val newRecord = MemoryRecord(
                content = newContent
            )
            newRecord to Unit
        }

        "Memory record replaced."
    }
}

internal data object DeleteTool {

    @Pipe
    internal interface Dependencies {

        val recordUpdater: RecordUpdater
    }

    @Serializable
    internal data class Argument(
        @LLMDescription(
            "The numeric id of the memory record, shown in brackets in the Memory records section.",
        )
        val id: Int,
    )

    internal val id: ToolId = ToolId("memory_delete")

    internal fun create(
        dependencies: Dependencies,
    ): ToolInfo<Argument, String> = ToolInfo.create(
        description = "Delete an existing memory record by its numeric id. " +
                "Use it to remove processed events and stale facts.",
    ) { argument ->
        dependencies.recordUpdater.updateRecord(
            id = argument.id.let(::MemoryRecordId),
        ) { null to Unit }

        "Memory record deleted."
    }
}
