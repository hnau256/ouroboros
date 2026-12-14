package org.hnau.bagent.processor.circle.memory

import ai.koog.agents.core.tools.annotations.LLMDescription
import arrow.core.Either
import arrow.core.getOrElse
import kotlinx.serialization.Serializable
import org.hnau.bagent.db.ToolId
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.memory.MemoryRecord
import org.hnau.bagent.dto.memory.MemoryRecordId
import org.hnau.bagent.dto.memory.MemoryUpdate
import org.hnau.bagent.dto.memory.markDown
import org.hnau.bagent.processor.circle.tool.ToolInfo
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue

data object CircleMemoryTools {

    @Pipe
    interface Dependencies {

        val addUpdate: (MemoryUpdate) -> Either<MarkDown, Unit>

        val nextRecordId: () -> MemoryRecordId

        val strings: Strings

        @Pipe
        interface WithAddUpdateOrFail {

            fun add(
                nextRecordId: () -> MemoryRecordId,
                strings: AddTool.Strings,
            ): AddTool.Dependencies

            fun replace(
                strings: ReplaceTool.Strings,
            ): ReplaceTool.Dependencies

            fun delete(
                strings: DeleteTool.Strings,
            ): DeleteTool.Dependencies
        }

        fun withAddUpdateOrFail(
            addUpdateOrFail: (MemoryUpdate) -> Unit,
        ): WithAddUpdateOrFail
    }

    data class Strings(
        val add: AddTool.Strings = AddTool.Strings(),
        val replace: ReplaceTool.Strings = ReplaceTool.Strings(),
        val delete: DeleteTool.Strings = DeleteTool.Strings(),
    )

    fun create(
        dependencies: Dependencies,
    ): List<KeyValue<ToolId, ToolInfo<*, *>>> {

        val withApplyUpdateOrFailDependencies = dependencies.withAddUpdateOrFail(
            addUpdateOrFail = { update ->
                dependencies.addUpdate(update).getOrElse { message ->
                    error(message.text)
                }
            },
        )

        return listOf(
            KeyValue(
                key = AddTool.id,
                value = AddTool.create(
                    dependencies = withApplyUpdateOrFailDependencies.add(
                        nextRecordId = dependencies.nextRecordId,
                        strings = dependencies.strings.add,
                    )
                )
            ),
            KeyValue(
                key = ReplaceTool.id,
                value = ReplaceTool.create(
                    dependencies = withApplyUpdateOrFailDependencies.replace(
                        strings = dependencies.strings.replace,
                    )
                )
            ),
            KeyValue(
                key = DeleteTool.id,
                value = DeleteTool.create(
                    dependencies = withApplyUpdateOrFailDependencies.delete(
                        strings = dependencies.strings.delete,
                    )
                )
            ),
        )
    }
}

data object AddTool {

    @Pipe
    interface Dependencies {

        val addUpdateOrFail: (MemoryUpdate) -> Unit

        val nextRecordId: () -> MemoryRecordId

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
        val addedRecordId = dependencies.nextRecordId()
        dependencies.addUpdateOrFail(
            MemoryUpdate.Add(
                content = MemoryRecord(
                    content = argument.content,
                ),
            )
        )
        dependencies.strings.added(addedRecordId).text
    }
}

data object ReplaceTool {

    @Pipe
    interface Dependencies {

        val addUpdateOrFail: (MemoryUpdate) -> Unit

        val strings: Strings
    }

    data class Strings(
        val description: String = "Replace the first occurrence of a substring in an existing memory record.",
        val success: MarkDown = MarkDown("Memory record replaced."),
    )

    @Serializable
    data class Argument(
        @LLMDescription(
            "The numeric id of the memory record, shown in brackets in the Memory records section.",
        )
        val id: Int,
        @LLMDescription(
            "The exact substring of the record content to replace. It must be present in the record.",
        )
        val replaceFrom: String,
        @LLMDescription("The text that replaces the first occurrence of replaceFrom.")
        val replaceTo: String,
    )

    val id: ToolId = ToolId("memory_replace")

    fun create(
        dependencies: Dependencies,
    ): ToolInfo<Argument, String> = ToolInfo.create(
        description = dependencies.strings.description,
    ) { argument ->
        dependencies.addUpdateOrFail(
            MemoryUpdate.Replace(
                id = MemoryRecordId(argument.id),
                replaceFrom = argument.replaceFrom,
                replaceTo = argument.replaceTo,
            )
        )
        dependencies.strings.success.text
    }
}

data object DeleteTool {

    @Pipe
    interface Dependencies {

        val addUpdateOrFail: (MemoryUpdate) -> Unit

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
        dependencies.addUpdateOrFail(
            MemoryUpdate.Delete(
                id = MemoryRecordId(argument.id),
            )
        )
        dependencies.strings.success.text
    }
}
