package org.hnau.bagent.processor.circle.memory

import ai.koog.agents.core.tools.SimpleTool
import ai.koog.agents.core.tools.ToolRegistry
import ai.koog.serialization.typeToken
import arrow.core.Either
import arrow.core.getOrElse
import kotlinx.serialization.Serializable
import org.hnau.bagent.i18n.MemoryStrings
import org.hnau.bagent.i18n.MemoryToolStrings
import org.hnau.bagent.dto.memory.MemoryRecord
import org.hnau.bagent.dto.memory.MemoryRecordId
import org.hnau.bagent.dto.memory.MemoryUpdate
import org.hnau.bagent.dto.memory.MemoryUpdateError
import org.hnau.commons.gen.pipe.annotations.Pipe

data object CircleMemoryTools {

    @Pipe
    interface Dependencies {

        val addUpdate: (MemoryUpdate) -> Either<MemoryUpdateError, Unit>

        val memoryStrings: MemoryStrings

        @Pipe
        interface WithAddUpdateOrFail {

            fun add(): AddTool.Dependencies

            fun replace(): ReplaceTool.Dependencies

            fun delete(): DeleteTool.Dependencies
        }

        fun withAddUpdateOrFail(
            memoryToolStrings: MemoryToolStrings,
            addUpdateOrFail: (MemoryUpdate) -> Unit,
        ): WithAddUpdateOrFail
    }

    fun create(
        dependencies: Dependencies,
    ): ToolRegistry = ToolRegistry {
        val withApplyUpdateOrFailDependencies = dependencies.withAddUpdateOrFail(
            memoryToolStrings = dependencies.memoryStrings.tools,
            addUpdateOrFail = { update ->
                dependencies.addUpdate(update).getOrElse {
                    error(
                        it.describe(
                            strings = dependencies.memoryStrings,
                        )
                    )
                }
            }
        )
        tool(
            AddTool(
                dependencies = withApplyUpdateOrFailDependencies.add()
            ),
        )
        tool(
            ReplaceTool(
                dependencies = withApplyUpdateOrFailDependencies.replace()
            ),
        )
        tool(
            DeleteTool(
                dependencies = withApplyUpdateOrFailDependencies.delete()
            ),
        )
    }
}

class AddTool(
    private val dependencies: Dependencies,
) : SimpleTool<MemoryRecord>(
    argsType = typeToken<MemoryRecord>(),
    name = "memory_add",
    description = dependencies.memoryToolStrings.addDescription.text,
) {

    @Pipe
    interface Dependencies {

        val addUpdateOrFail: (MemoryUpdate) -> Unit

        val memoryToolStrings: MemoryToolStrings
    }

    override suspend fun execute(
        args: MemoryRecord,
    ): String {
        dependencies.addUpdateOrFail(
            MemoryUpdate.Add(
                content = args
            )
        )
        return dependencies.memoryToolStrings.addSuccess.text
    }
}

class ReplaceTool(
    private val dependencies: Dependencies,
) : SimpleTool<ReplaceTool.Args>(
    argsType = typeToken<Args>(),
    name = "memory_replace",
    description = dependencies.memoryToolStrings.replaceDescription.text,
) {

    @Pipe
    interface Dependencies {

        val addUpdateOrFail: (MemoryUpdate) -> Unit

        val memoryToolStrings: MemoryToolStrings
    }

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
        return dependencies.memoryToolStrings.replaceSuccess.text
    }
}

class DeleteTool(
    private val dependencies: Dependencies,
) : SimpleTool<MemoryRecordId>(
    argsType = typeToken<MemoryRecordId>(),
    name = "memory_delete",
    description = dependencies.memoryToolStrings.deleteDescription.text,
) {

    @Pipe
    interface Dependencies {

        val addUpdateOrFail: (MemoryUpdate) -> Unit

        val memoryToolStrings: MemoryToolStrings
    }

    override suspend fun execute(
        args: MemoryRecordId,
    ): String {
        dependencies.addUpdateOrFail(
            MemoryUpdate.Delete(
                id = args,
            )
        )
        return dependencies.memoryToolStrings.deleteSuccess.text
    }
}