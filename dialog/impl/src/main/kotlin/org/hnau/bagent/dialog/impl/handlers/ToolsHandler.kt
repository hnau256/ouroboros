package org.hnau.bagent.dialog.impl.handlers

import arrow.core.NonEmptyList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import org.hnau.bagent.dialog.api.tool.ToolDefinition
import org.hnau.bagent.dialog.api.tool.ToolId
import org.hnau.bagent.dialog.impl.ToolCall
import org.hnau.bagent.dialog.impl.fold
import org.hnau.bagent.dialog.impl.utils.DBToolState
import org.hnau.bagent.dialog.impl.utils.execute
import org.hnau.commons.kotlin.foldNullable

internal fun CoroutineScope.handleTools(
    calls: NonEmptyList<ToolCall>,
    getTools: suspend () -> Map<ToolId, ToolDefinition<*, *, *, *, *>>,
) {
    calls.forEach { call ->
        call.state.value.fold(
            ifExecuting = { progress, updateProgress, complete ->
                launch {
                    complete(
                        executeCall(
                            call = call,
                            progress = progress,
                            updateProgress = updateProgress,
                            getTools = getTools,
                        )
                    )
                }
            },
            ifCompleted = {},
        )
    }
}

private suspend fun executeCall(
    call: ToolCall,
    progress: JsonElement,
    updateProgress: suspend (DBToolState.InProgress) -> Unit,
    getTools: suspend () -> Map<ToolId, ToolDefinition<*, *, *, *, *>>,
): DBToolState = getTools()[call.toolId].foldNullable(
    ifNull = { DBToolState.SystemError("Unknown tool: ${call.toolId.id}") },
    ifNotNull = { tool ->
        tool.execute(
            arguments = call.arguments,
            initialState = progress,
            onStateChanged = updateProgress,
        )
    },
)
