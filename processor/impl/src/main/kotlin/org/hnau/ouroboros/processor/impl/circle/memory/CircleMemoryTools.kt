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
import org.hnau.ouroboros.processor.api.memory.MemoryRecord
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.impl.asciikey.AsciiKey
import org.hnau.ouroboros.processor.impl.asciikey.AsciiKeyAllocator
import org.hnau.ouroboros.processor.impl.circle.tool.ToolInfo

internal interface RecordUpdater {

    fun <R> updateRecord(
        id: AsciiKey,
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
        asciiKeyAllocator: AsciiKeyAllocator,
    ): List<KeyValue<ToolId, ToolInfo<*, *>>> {

        val recordUpdater: RecordUpdater = object : RecordUpdater {

            override fun <R> updateRecord(
                id: AsciiKey,
                update: (MemoryRecord) -> Pair<MemoryRecord?, R>,
            ): R = dependencies
                .circleMemoryStateUpdater
                .updateCircleMemoryState { currentState ->
                    (val newState = first, val resultOrNone = second) = currentState
                        .fold<_, Pair<CircleMemoryState, Option<R>>>(
                            initial = emptyList<KeyValue<AsciiKey, MemoryRecord>>() to None,
                        ) { (val state = first, val resultOrNone = second), idWithRecord ->

                            (val currentId = key, val record = value) = idWithRecord
                            if (resultOrNone.isSome() || id != currentId) {
                                val stateWithRecord = state + idWithRecord
                                return@fold stateWithRecord to resultOrNone
                            }

                            (val updatedRecordOrNull = first, val result = second) = update(record)
                            val newState: CircleMemoryState = updatedRecordOrNull.foldNullable(
                                ifNull = { state },
                                ifNotNull = { updatedRecord ->
                                    val newItem = KeyValue(
                                        key = id,
                                        value = updatedRecord,
                                    )
                                    state + newItem
                                }
                            )
                            newState to Some(result)
                        }
                    val result = resultOrNone.getOrElse {
                        error("Memory record ${id.code} is not found.")
                    }
                    newState to result
                }

        }

        return listOf(
            KeyValue(
                key = AddTool.id,
                value = AddTool.create(
                    dependencies = dependencies.add(),
                    asciiKeyAllocator = asciiKeyAllocator,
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
        asciiKeyAllocator: AsciiKeyAllocator,
    ): ToolInfo<Argument, String> = ToolInfo.create(
        description = "Add a new memory record. Returns the id of the added record.",
    ) { argument ->
        val addedId = asciiKeyAllocator.next()
        dependencies
            .circleMemoryStateUpdater
            .updateCircleMemoryState { current ->
                val newRecord = KeyValue(
                    key = addedId,
                    value = MemoryRecord(argument.content)
                )
                val newState = current + newRecord
                newState to Unit
            }
        "Memory record added with id ${addedId.code}."
    }
}

internal data object ReplaceTool {

    @Pipe
    internal interface Dependencies {

        val recordUpdater: RecordUpdater
    }

    @Serializable
    internal data class Argument(
        //TODO Create AsciiKey data class to move LLMDescriptionInside
        @LLMDescription(
            "The 4-character key shown before the memory record content in the Memory records section.",
        )
        val id: AsciiKey,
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
            id = argument.id,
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
            "The 4-character key shown before the memory record content in the Memory records section.",
        )
        val id: AsciiKey,
    )

    internal val id: ToolId = ToolId("memory_delete")

    internal fun create(
        dependencies: Dependencies,
    ): ToolInfo<Argument, String> = ToolInfo.create(
        description = "Delete an existing memory record by its 4-character key.",
    ) { argument ->
        dependencies.recordUpdater.updateRecord(
            id = argument.id,
        ) { null to Unit }

        "Memory record deleted."
    }
}
