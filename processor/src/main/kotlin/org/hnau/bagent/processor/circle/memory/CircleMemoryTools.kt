package org.hnau.bagent.processor.circle.memory

import ai.koog.agents.core.tools.SimpleTool
import ai.koog.agents.core.tools.ToolRegistry
import ai.koog.serialization.typeToken
import arrow.core.Either
import arrow.core.getOrElse
import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.memory.MemoryRecord
import org.hnau.bagent.dto.memory.MemoryRecordId
import org.hnau.bagent.dto.memory.MemoryUpdate
import org.hnau.commons.gen.pipe.annotations.Pipe

data object CircleMemoryTools {

    @Pipe
    interface Dependencies {

        val addUpdate: (MemoryUpdate) -> Either<MarkDown, Unit>

        val strings: Strings

        @Pipe
        interface WithAddUpdateOrFail {

            fun add(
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
    ): ToolRegistry = ToolRegistry {
        val withApplyUpdateOrFailDependencies = dependencies.withAddUpdateOrFail(
            addUpdateOrFail = { update ->
                dependencies.addUpdate(update).getOrElse { message ->
                    error(message.text)
                }
            }
        )
        tool(
            AddTool(
                dependencies = withApplyUpdateOrFailDependencies.add(
                    strings = dependencies.strings.add,
                )
            ),
        )
        tool(
            ReplaceTool(
                dependencies = withApplyUpdateOrFailDependencies.replace(
                    strings = dependencies.strings.replace,
                )
            ),
        )
        tool(
            DeleteTool(
                dependencies = withApplyUpdateOrFailDependencies.delete(
                    strings = dependencies.strings.delete,
                )
            ),
        )
    }
}

class AddTool(
    private val dependencies: Dependencies,
) : SimpleTool<MemoryRecord>(
    argsType = typeToken<MemoryRecord>(),
    name = "memory_add",
    description = dependencies.strings.addDescription.text,
) {

    @Pipe
    interface Dependencies {

        val addUpdateOrFail: (MemoryUpdate) -> Unit

        val strings: Strings
    }

    data class Strings(
        val addDescription: MarkDown = MarkDown("Add a new memory record. Returns the id of the added record."),
        val addSuccess: MarkDown = MarkDown("Memory record added."),
    )

    override suspend fun execute(
        args: MemoryRecord,
    ): String {
        dependencies.addUpdateOrFail(
            MemoryUpdate.Add(
                content = args
            )
        )
        return dependencies.strings.addSuccess.text
    }
}

class ReplaceTool(
    private val dependencies: Dependencies,
) : SimpleTool<ReplaceTool.Args>(
    argsType = typeToken<Args>(),
    name = "memory_replace",
    description = dependencies.strings.replaceDescription.text,
) {

    @Pipe
    interface Dependencies {

        val addUpdateOrFail: (MemoryUpdate) -> Unit

        val strings: Strings
    }

    data class Strings(
        val replaceDescription: MarkDown = MarkDown("Replace the content of an existing memory record identified by its id."),
        val replaceSuccess: MarkDown = MarkDown("Memory record replaced."),
    )

    @Serializable
    data class Args(
        val id: MemoryRecordId,
        val replaceFrom: String,
        val replaceTo: String,
    )

    override suspend fun execute(
        args: Args,
    ): String {
        dependencies.addUpdateOrFail(
            MemoryUpdate.Replace(
                id = args.id,
                replaceFrom = args.replaceFrom,
                replaceTo = args.replaceTo,
            )
        )
        return dependencies.strings.replaceSuccess.text
    }
}

class DeleteTool(
    private val dependencies: Dependencies,
) : SimpleTool<MemoryRecordId>(
    argsType = typeToken<MemoryRecordId>(),
    name = "memory_delete",
    description = dependencies.strings.deleteDescription.text,
) {

    @Pipe
    interface Dependencies {

        val addUpdateOrFail: (MemoryUpdate) -> Unit

        val strings: Strings
    }

    data class Strings(
        val deleteDescription: MarkDown = MarkDown("Delete an existing memory record identified by its id."),
        val deleteSuccess: MarkDown = MarkDown("Memory record deleted."),
    )

    override suspend fun execute(
        args: MemoryRecordId,
    ): String {
        dependencies.addUpdateOrFail(
            MemoryUpdate.Delete(
                id = args,
            )
        )
        return dependencies.strings.deleteSuccess.text
    }
}
