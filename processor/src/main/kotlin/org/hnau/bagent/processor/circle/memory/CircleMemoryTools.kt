package org.hnau.bagent.processor.circle.memory

import ai.koog.agents.core.tools.annotations.LLMDescription
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.getOrElse
import kotlinx.serialization.Serializable
import org.hnau.bagent.db.ToolId
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.memory.MemoryRecord
import org.hnau.bagent.dto.memory.MemoryRecordAge
import org.hnau.bagent.processor.circle.tool.ToolInfo
import org.hnau.bagent.processor.memory.dto.MemoryRecordId
import org.hnau.bagent.processor.memory.dto.markDown
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.foldNullable
import org.hnau.commons.kotlin.ifNull

interface RecordUpdater {

    fun <R> updateRecord(
        id: MemoryRecordId,
        update: (MemoryRecord) -> Pair<MemoryRecord?, R>,
    ): R
}

data object CircleMemoryTools {

    @Pipe
    interface Dependencies {

        val circleMemoryStateUpdater: CircleMemoryStateUpdater

        fun add(): AddTool.Dependencies

        fun replace(
            recordUpdater: RecordUpdater,
        ): ReplaceTool.Dependencies

        fun delete(
            recordUpdater: RecordUpdater,
        ): DeleteTool.Dependencies
    }

    fun create(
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
                            initial = currentState to None,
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
                        error(recordNotFound(id).text)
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

private fun recordNotFound(id: MemoryRecordId): MarkDown =
    MarkDown("Memory record ${id.markDown.text} is not found.")

data object AddTool {

    private const val Description: String = "Add a new memory record. Returns the id of the added record."
    private const val ContentDescription: String = "The text content of the new memory record."

    @Pipe
    interface Dependencies {

        val circleMemoryStateUpdater: CircleMemoryStateUpdater
    }

    @Serializable
    data class Argument(
        @LLMDescription(ContentDescription)
        val content: String,
    )

    val id: ToolId = ToolId("memory_add")

    fun create(
        dependencies: Dependencies,
    ): ToolInfo<Argument, String> = ToolInfo.create(
        description = Description,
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
        added(addedId).text
    }

    private fun added(id: MemoryRecordId): MarkDown =
        MarkDown("Memory record added with id ${id.markDown.text}.")
}

data object ReplaceTool {

    private const val Description: String = "Replace the only occurrence of a substring in an existing memory record."
    private const val IdDescription: String =
        "The numeric id of the memory record, shown in brackets in the Memory records section."
    private const val ReplaceFromDescription: String =
        "The exact substring of the record content to replace. It must occur exactly once in the record."
    private const val ReplaceToDescription: String = "The text that replaces replaceFrom."

    private val Success: MarkDown = MarkDown("Memory record replaced.")
    private val EmptySubstringToReplace: MarkDown = MarkDown("Cannot replace an empty substring.")

    @Pipe
    interface Dependencies {

        val recordUpdater: RecordUpdater
    }

    @Serializable
    data class Argument(
        @LLMDescription(IdDescription)
        val id: Int,
        @LLMDescription(ReplaceFromDescription)
        val replaceFrom: String,
        @LLMDescription(ReplaceToDescription)
        val replaceTo: String,
    )

    val id: ToolId = ToolId("memory_replace")

    fun create(
        dependencies: Dependencies,
    ): ToolInfo<Argument, String> = ToolInfo.create(
        description = Description,
    ) { argument ->

        val replaceFrom = argument.replaceFrom
        if (replaceFrom.isEmpty()) {
            error(EmptySubstringToReplace.text)
        }
        if (replaceFrom == argument.replaceTo) {
            error(unableReplaceSubstringWithSame(replaceFrom).text)
        }

        dependencies.recordUpdater.updateRecord(
            id = argument.id.let(::MemoryRecordId),
        ) { recordToUpdate ->

            val oldContent = recordToUpdate.content
            val firstOccurrenceIndex = oldContent.indexOf(replaceFrom)
            if (firstOccurrenceIndex < 0) {
                error(substringToReplaceNotFound(replaceFrom).text)
            }

            val nextOccurrenceIndex = oldContent.indexOf(
                string = replaceFrom,
                startIndex = firstOccurrenceIndex + 1,
            )
            if (nextOccurrenceIndex != -1) {
                error(
                    substringToReplaceFoundMoreThanOneTime(replaceFrom).text
                )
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

        Success.text
    }

    private fun substringToReplaceNotFound(substring: String): MarkDown =
        MarkDown("Substring \"$substring\" is not found in the memory record.")

    private fun substringToReplaceFoundMoreThanOneTime(substring: String): MarkDown =
        MarkDown("Substring \"$substring\" occurs more than once in the memory record.")

    private fun unableReplaceSubstringWithSame(substring: String): MarkDown =
        MarkDown("Cannot replace substring \"$substring\" with itself.")
}

data object DeleteTool {

    private const val Description: String = "Delete an existing memory record by its numeric id."
    private const val IdDescription: String =
        "The numeric id of the memory record, shown in brackets in the Memory records section."
    private val Success: MarkDown = MarkDown("Memory record deleted.")

    @Pipe
    interface Dependencies {

        val recordUpdater: RecordUpdater
    }

    @Serializable
    data class Argument(
        @LLMDescription(IdDescription)
        val id: Int,
    )

    val id: ToolId = ToolId("memory_delete")

    fun create(
        dependencies: Dependencies,
    ): ToolInfo<Argument, String> = ToolInfo.create(
        description = Description,
    ) { argument ->
        dependencies.recordUpdater.updateRecord(
            id = argument.id.let(::MemoryRecordId),
        ) { null to Unit }

        Success.text
    }
}
