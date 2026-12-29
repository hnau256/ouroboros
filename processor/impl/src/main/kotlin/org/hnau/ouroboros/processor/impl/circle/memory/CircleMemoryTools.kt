package org.hnau.ouroboros.processor.impl.circle.memory

import ai.koog.agents.core.tools.annotations.LLMDescription
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.dto.asciikey.AsciiKey
import org.hnau.ouroboros.processor.api.memory.MemoryRecord
import org.hnau.ouroboros.processor.api.memory.MemoryRecordId
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.impl.asciikey.AsciiKeyAllocator
import org.hnau.ouroboros.processor.impl.circle.tool.ToolInfo
import org.hnau.ouroboros.processor.impl.tool.AsciiKeyLLMDescription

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
        asciiKeyAllocator: AsciiKeyAllocator,
    ): List<KeyValue<ToolId, ToolInfo<*, *>>> {

        val recordUpdater: RecordUpdater = object : RecordUpdater {

            override fun <R> updateRecord(
                id: MemoryRecordId,
                update: (MemoryRecord) -> Pair<MemoryRecord?, R>,
            ): R = dependencies
                .circleMemoryStateUpdater
                .updateCircleMemoryState { currentState ->
                    val record = currentState[id]
                        ?: error("Memory record ${id.key.code} is not found.")
                    (val updatedRecordOrNull = first, val result = second) = update(record)
                    val newState = updatedRecordOrNull.foldNullable(
                        ifNull = { currentState - id },
                        ifNotNull = { updatedRecord ->
                            currentState + (id to updatedRecord)
                        },
                    )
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
        val addedId = MemoryRecordId(asciiKeyAllocator.next())
        dependencies
            .circleMemoryStateUpdater
            .updateCircleMemoryState { current ->
                val newState = current + (addedId to MemoryRecord(argument.content))
                newState to Unit
            }
        "Memory record added with id ${addedId.key.code}."
    }
}

internal data object ReplaceTool {

    @Pipe
    internal interface Dependencies {

        val recordUpdater: RecordUpdater
    }

    @Serializable
    internal data class Argument(
        @LLMDescription(AsciiKeyLLMDescription)
        val id: MemoryRecordId,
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
        @LLMDescription(AsciiKeyLLMDescription)
        val id: MemoryRecordId,
    )

    internal val id: ToolId = ToolId("memory_delete")

    internal fun create(
        dependencies: Dependencies,
    ): ToolInfo<Argument, String> = ToolInfo.create(
        description = "Delete an existing memory record by its ${AsciiKey.KEY_LENGTH}-character key.",
    ) { argument ->
        dependencies.recordUpdater.updateRecord(
            id = argument.id,
        ) { null to Unit }

        "Memory record deleted."
    }
}
