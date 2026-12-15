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

        val strings: Strings

        fun add(
            strings: AddTool.Strings,
        ): AddTool.Dependencies

        fun replace(
            strings: ReplaceTool.Strings,
            recordUpdater: RecordUpdater,
        ): ReplaceTool.Dependencies

        fun delete(
            strings: DeleteTool.Strings,
            recordUpdater: RecordUpdater,
        ): DeleteTool.Dependencies
    }

    data class Strings(
        val recordNotFound: (MemoryRecordId) -> MarkDown = { id ->
            MarkDown("Memory record ${id.markDown.text} is not found.")
        },
        val add: AddTool.Strings = AddTool.Strings(),
        val replace: ReplaceTool.Strings = ReplaceTool.Strings(),
        val delete: DeleteTool.Strings = DeleteTool.Strings(),
    )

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
                        error(dependencies.strings.recordNotFound(id).text)
                    }
                    newState to result
                }

        }

        return listOf(
            KeyValue(
                key = AddTool.id,
                value = AddTool.create(
                    dependencies = dependencies.add(
                        strings = dependencies.strings.add,
                    )
                )
            ),
            KeyValue(
                key = ReplaceTool.id,
                value = ReplaceTool.create(
                    dependencies = dependencies.replace(
                        strings = dependencies.strings.replace,
                        recordUpdater = recordUpdater,
                    )
                )
            ),
            KeyValue(
                key = DeleteTool.id,
                value = DeleteTool.create(
                    dependencies = dependencies.delete(
                        strings = dependencies.strings.delete,
                        recordUpdater = recordUpdater,
                    )
                )
            ),
        )
    }
}

data object AddTool {

    @Pipe
    interface Dependencies {

        val circleMemoryStateUpdater: CircleMemoryStateUpdater

        val strings: Strings
    }

    data class Strings(
        val description: String = "Add a new memory record. Returns the id of the added record.",
        val added: (MemoryRecordId) -> MarkDown = { id ->
            MarkDown("Memory record added with id ${id.markDown.text}.")
        },
    )

    @Serializable
    data class Argument(
        @LLMDescription("The text content of the new memory record.")
        val content: String,
    )

    val id: ToolId = ToolId("memory_add")

    fun create(
        dependencies: Dependencies,
    ): ToolInfo<Argument, String> = ToolInfo.create(
        description = dependencies.strings.description,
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
        dependencies.strings.added(addedId).text
    }
}

data object ReplaceTool {

    @Pipe
    interface Dependencies {

        val recordUpdater: RecordUpdater

        val strings: Strings
    }

    data class Strings(
        val description: String = "Replace the only occurrence of a substring in an existing memory record.",
        val success: MarkDown = MarkDown("Memory record replaced."),
        val substringToReplaceNotFound: (String) -> MarkDown = { substring ->
            MarkDown("Substring \"$substring\" is not found in the memory record.")
        },
        val substringToReplaceFoundMoreThanOneTime: (String) -> MarkDown = { substring ->
            MarkDown("Substring \"$substring\" occurs more than once in the memory record.")
        },
        val unableReplaceSubstringWithSame: (String) -> MarkDown = { substring ->
            MarkDown("Cannot replace substring \"$substring\" with itself.")
        },
        val emptySubstringToReplace: MarkDown = MarkDown("Cannot replace an empty substring."),
    )

    @Serializable
    data class Argument(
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

    val id: ToolId = ToolId("memory_replace")

    fun create(
        dependencies: Dependencies,
    ): ToolInfo<Argument, String> = ToolInfo.create(
        description = dependencies.strings.description,
    ) { argument ->

        val replaceFrom = argument.replaceFrom
        if (replaceFrom.isEmpty()) {
            error(dependencies.strings.emptySubstringToReplace.text)
        }
        if (replaceFrom == argument.replaceTo) {
            error(dependencies.strings.unableReplaceSubstringWithSame(replaceFrom).text)
        }

        dependencies.recordUpdater.updateRecord(
            id = argument.id.let(::MemoryRecordId),
        ) { recordToUpdate ->

            val oldContent = recordToUpdate.content
            val firstOccurrenceIndex = oldContent.indexOf(replaceFrom)
            if (firstOccurrenceIndex < 0) {
                error(dependencies.strings.substringToReplaceNotFound(replaceFrom).text)
            }

            val nextOccurrenceIndex = oldContent.indexOf(
                string = replaceFrom,
                startIndex = firstOccurrenceIndex + 1,
            )
            if (nextOccurrenceIndex != -1) {
                error(
                    dependencies
                        .strings
                        .substringToReplaceFoundMoreThanOneTime(replaceFrom)
                        .text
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

        dependencies.strings.success.text
    }
}

data object DeleteTool {

    @Pipe
    interface Dependencies {

        val recordUpdater: RecordUpdater

        val strings: Strings
    }

    data class Strings(
        val description: String = "Delete an existing memory record by its numeric id.",
        val success: MarkDown = MarkDown("Memory record deleted."),
    )

    @Serializable
    data class Argument(
        @LLMDescription(
            "The numeric id of the memory record, shown in brackets in the Memory records section.",
        )
        val id: Int,
    )

    val id: ToolId = ToolId("memory_delete")

    fun create(
        dependencies: Dependencies,
    ): ToolInfo<Argument, String> = ToolInfo.create(
        description = dependencies.strings.description,
    ) { argument ->
        dependencies.recordUpdater.updateRecord(
            id = argument.id.let(::MemoryRecordId),
        ) { null to Unit }

        dependencies.strings.success.text
    }
}
