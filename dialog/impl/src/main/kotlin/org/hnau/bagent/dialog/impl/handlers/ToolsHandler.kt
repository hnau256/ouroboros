package org.hnau.bagent.dialog.impl.handlers

import arrow.core.NonEmptyList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import org.hnau.bagent.dialog.impl.DialogDependencies
import org.hnau.bagent.dialog.impl.ToolCallInfo
import org.hnau.bagent.dialog.impl.storage.DialogStorage
import org.hnau.bagent.dialog.impl.utils.DBToolState
import org.hnau.bagent.dialog.impl.utils.assistantOrNull
import org.hnau.bagent.dialog.impl.utils.execute
import org.hnau.bagent.dialog.impl.utils.fold
import org.hnau.bagent.dialog.impl.utils.toolOrNull

internal fun <S> CoroutineScope.handleTools(
    calls: NonEmptyList<ToolCallInfo>,
    storage: DialogStorage<S>,
    dependencies: DialogDependencies<S>,
) {
    calls.forEach { call ->
        storage
            .currentToolState(call)
            ?.fold(
                ifInProgress = { state ->
                    launch {
                        executeCall(
                            call = call,
                            initialState = state,
                            storage = storage,
                            dependencies = dependencies,
                        )
                    }
                },
                ifSuccess = {},
                ifError = {},
                ifSystemError = {},
            )
    }
}

private fun DialogStorage<*>.currentToolState(
    call: ToolCallInfo,
): DBToolState? = record
    .value
    .lastMessage
    .value
    .assistantOrNull()
    ?.parts
    ?.firstNotNullOfOrNull { part -> part.toolOrNull()?.takeIf { tool -> tool.callId == call.callId } }
    ?.state

private suspend fun <S> executeCall(
    call: ToolCallInfo,
    initialState: JsonElement,
    storage: DialogStorage<S>,
    dependencies: DialogDependencies<S>,
) {
    val result = dependencies
        .getTools(storage.record.value.state)[call.toolId]
        ?.execute(
            arguments = call.arguments,
            initialState = initialState,
            context = storage.dialogState,
            onStateChanged = { state -> storage.updateToolProgress(call.callId, state) },
        )
        ?: DBToolState.SystemError("Unknown tool: ${call.toolId.id}")
    storage.completeToolCall(
        callId = call.callId,
        result = result,
    )
}
