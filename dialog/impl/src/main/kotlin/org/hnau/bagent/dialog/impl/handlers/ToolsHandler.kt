package org.hnau.bagent.dialog.impl.handlers

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.hnau.bagent.dialog.impl.DialogDependencies
import org.hnau.bagent.dialog.impl.InProgressCall
import org.hnau.bagent.dialog.impl.storage.DialogStorage
import org.hnau.bagent.dialog.impl.utils.DBToolState
import org.hnau.bagent.dialog.impl.utils.executeJson
import org.hnau.bagent.dialog.impl.utils.reduceDialogState
import org.hnau.commons.kotlin.coroutines.flow.state.mapListReusable

internal fun <S> CoroutineScope.handleTools(
    calls: StateFlow<List<InProgressCall>>,
    storage: DialogStorage<S>,
    dependencies: DialogDependencies<S>,
) {
    calls.mapListReusable(
        scope = this,
        extractKey = InProgressCall::callId,
    ) { callScope, call ->
        callScope.launch {
            executeCall(
                call = call,
                storage = storage,
                dependencies = dependencies,
            )
        }
    }
}

private suspend fun <S> executeCall(
    call: InProgressCall,
    storage: DialogStorage<S>,
    dependencies: DialogDependencies<S>,
) {
    val tools = dependencies.getTools(storage.record.value.state)
    val result = tools[call.toolId]
        ?.tool
        ?.executeJson(
            arguments = call.arguments,
            initialState = call.state,
            onStateChanged = { state -> storage.updateToolProgress(call.callId, state) },
        )
        ?: DBToolState.SystemError("Unknown tool: ${call.toolId.id}")
    storage.completeToolCall(
        callId = call.callId,
        result = result,
        reduceDialogState = { dialogState, message -> message.reduceDialogState(dialogState, tools) },
    )
}
