package org.hnau.bagent.dialog.impl

import arrow.core.NonEmptyList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonElement
import org.hnau.bagent.dialog.api.message.RequestMessage
import org.hnau.bagent.dialog.api.tool.ToolCallId
import org.hnau.bagent.dialog.api.tool.ToolId
import org.hnau.bagent.dialog.impl.storage.DialogStorage
import org.hnau.bagent.dialog.impl.utils.DBMessage
import org.hnau.bagent.dialog.impl.utils.DBToolState
import org.hnau.bagent.dialog.impl.utils.fold
import org.hnau.bagent.dialog.impl.utils.toolStateOrNull
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mapStateLite

@Fold
sealed interface DialogState {

    data class LLM(
        val addAnswer: suspend (parts: NonEmptyList<DBMessage.Assistant.Part>) -> Unit,
    ) : DialogState

    data class Tools(
        val calls: NonEmptyList<ToolCall>,
    ) : DialogState

    data class UserInput(
        val addInput: suspend (messages: NonEmptyList<RequestMessage>) -> Unit,
    ) : DialogState
}

data class ToolCall(
    val toolId: ToolId,
    val arguments: String,
    val state: StateFlow<ToolCallState>,
)

@Fold
sealed interface ToolCallState {

    data class Executing(
        val progress: JsonElement,
        val updateProgress: suspend (state: DBToolState.InProgress) -> Unit,
        val complete: suspend (result: DBToolState) -> Unit,
    ) : ToolCallState

    data object Completed : ToolCallState
}

internal fun <D> DialogStorage<D>.dialogState(
    scope: CoroutineScope,
): StateFlow<DialogState> = lastMessage
    .mapState(scope) { lastMessage -> lastMessage.toDialogStep() }
    .mapState(scope) { step -> step.toDialogState(this) }

private fun <D> DialogStep.toDialogState(
    storage: DialogStorage<D>,
): DialogState = fold(
    ifLLM = { messageIndex ->
        DialogState.LLM { parts ->
            storage.addAssistantMessage(
                afterIndex = messageIndex,
                parts = parts,
            )
        }
    },
    ifTools = { messageIndex, calls ->
        DialogState.Tools(
            calls = calls.map { call ->
                ToolCall(
                    toolId = call.toolId,
                    arguments = call.arguments,
                    state = storage.lastMessage.mapStateLite { lastMessage ->
                        lastMessage.toToolCallState(
                            messageIndex = messageIndex,
                            callId = call.callId,
                            storage = storage,
                        )
                    },
                )
            },
        )
    },
    ifUserInput = { messageIndex ->
        DialogState.UserInput { messages ->
            storage.addUserInput(
                afterIndex = messageIndex,
                messages = messages,
            )
        }
    },
)

private fun <D> IndexedValue<DBMessage>.toToolCallState(
    messageIndex: Int,
    callId: ToolCallId,
    storage: DialogStorage<D>,
): ToolCallState = takeIf { lastMessage -> lastMessage.index == messageIndex }
    ?.value
    ?.toolStateOrNull(callId)
    ?.fold(
        ifInProgress = { progress ->
            ToolCallState.Executing(
                progress = progress,
                updateProgress = { state ->
                    storage.setToolState(
                        messageIndex = messageIndex,
                        callId = callId,
                        state = state,
                    )
                },
                complete = { result ->
                    storage.setToolState(
                        messageIndex = messageIndex,
                        callId = callId,
                        state = result,
                    )
                },
            )
        },
        ifSuccess = { ToolCallState.Completed },
        ifError = { ToolCallState.Completed },
        ifSystemError = { ToolCallState.Completed },
    )
    ?: ToolCallState.Completed
