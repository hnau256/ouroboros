package org.hnau.bagent.dialog.impl

import ai.koog.agents.core.tools.SimpleTool
import ai.koog.agents.core.tools.ToolRegistry
import ai.koog.agents.core.tools.fail
import ai.koog.serialization.typeToken
import kotlinx.serialization.Serializable
import org.hnau.bagent.dialog.api.CircleStrings
import org.hnau.bagent.dialog.api.DialogTools
import org.hnau.bagent.dto.markdown.MarkDown

internal const val FINISH_TOOL_NAME = "finish"

private const val MEMORY_ADD_TOOL_NAME = "memory_add"
private const val MEMORY_REPLACE_TOOL_NAME = "memory_replace"
private const val MEMORY_DELETE_TOOL_NAME = "memory_delete"

internal fun createCircleTools(
    memory: CircleMemoryHolder,
    strings: CircleStrings,
    extraTools: DialogTools,
): DialogTools = extraTools + ToolRegistry {
    tool(MemoryAddTool(memory, strings))
    tool(MemoryReplaceTool(memory, strings))
    tool(MemoryDeleteTool(memory, strings))
    tool(FinishTool(strings))
}

private class MemoryAddTool(
    private val memory: CircleMemoryHolder,
    private val strings: CircleStrings,
) : SimpleTool<MemoryAddArgs>(
    argsType = typeToken<MemoryAddArgs>(),
    name = MEMORY_ADD_TOOL_NAME,
    description = strings.memory.tools.addDescription.text,
) {

    override suspend fun execute(
        args: MemoryAddArgs,
    ): String {
        val index = memory.add(MarkDown(args.content))
        return strings.memory.tools.addSuccess(index).text
    }
}

private class MemoryReplaceTool(
    private val memory: CircleMemoryHolder,
    private val strings: CircleStrings,
) : SimpleTool<MemoryReplaceArgs>(
    argsType = typeToken<MemoryReplaceArgs>(),
    name = MEMORY_REPLACE_TOOL_NAME,
    description = strings.memory.tools.replaceDescription.text,
) {

    override suspend fun execute(
        args: MemoryReplaceArgs,
    ): String = memory
        .replace(
            index = args.index,
            content = MarkDown(args.content),
        )
        .fold(
            ifLeft = { error -> fail(error.toText(strings)) },
            ifRight = { strings.memory.tools.replaceSuccess(args.index).text },
        )
}

private class MemoryDeleteTool(
    private val memory: CircleMemoryHolder,
    private val strings: CircleStrings,
) : SimpleTool<MemoryDeleteArgs>(
    argsType = typeToken<MemoryDeleteArgs>(),
    name = MEMORY_DELETE_TOOL_NAME,
    description = strings.memory.tools.deleteDescription.text,
) {

    override suspend fun execute(
        args: MemoryDeleteArgs,
    ): String = memory
        .delete(index = args.index)
        .fold(
            ifLeft = { error -> fail(error.toText(strings)) },
            ifRight = { strings.memory.tools.deleteSuccess(args.index).text },
        )
}

private class FinishTool(
    strings: CircleStrings,
) : SimpleTool<FinishArgs>(
    argsType = typeToken<FinishArgs>(),
    name = FINISH_TOOL_NAME,
    description = strings.finish.toolDescription.text,
) {

    private val handledByRuntimeMessage = strings.finish.handledByRuntime.text

    override suspend fun execute(
        args: FinishArgs,
    ): String = fail(handledByRuntimeMessage)
}

private fun CircleMemoryError.toText(
    strings: CircleStrings,
): String = fold(
    ifRecordNotFound = { index -> strings.memory.tools.recordNotFound(index).text },
    ifRecordAlreadyDeleted = { index -> strings.memory.tools.recordAlreadyDeleted(index).text },
)

@Serializable
private data class MemoryAddArgs(
    val content: String,
)

@Serializable
private data class MemoryReplaceArgs(
    val index: Int,
    val content: String,
)

@Serializable
private data class MemoryDeleteArgs(
    val index: Int,
)

@Serializable
private class FinishArgs
