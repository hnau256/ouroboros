package org.hnau.bagent.dialog.impl

import arrow.core.NonEmptyList
import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonElement
import org.hnau.bagent.dialog.api.message.RequestMessage
import org.hnau.bagent.dialog.api.tool.ToolId
import org.hnau.bagent.dialog.impl.storage.DialogStorage
import org.hnau.bagent.dialog.impl.storage.StoredToolCall
import org.hnau.bagent.dialog.impl.storage.fold
import org.hnau.bagent.dialog.impl.utils.DBMessage
import org.hnau.bagent.dialog.impl.utils.DBToolState
import org.hnau.bagent.dialog.impl.utils.fold
import org.hnau.bagent.dialog.impl.utils.combineAll
import org.hnau.bagent.dialog.impl.utils.inProgressOrNull
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import kotlin.time.Instant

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
): StateFlow<DialogState> = lastMessage.flatMapWithScope(scope) { messageScope, lastMessage ->
    val llm = DialogState.LLM { parts ->
        addAssistantMessage(
            after = lastMessage.timestamp,
            parts = parts,
        )
    }
    lastMessage.value.fold(
        ifRequest = { MutableStateFlow(llm) },
        ifAssistant = { toolCalls ->
            toolCalls
                .toNonEmptyListOrNull()
                ?.let { calls ->
                    val tools = DialogState.Tools(
                        calls = calls.map { call -> call.toToolCall(messageScope, lastMessage.timestamp, this) },
                    )
                    calls
                        .map(StoredToolCall::state)
                        .combineAll(messageScope)
                        .mapState(messageScope) { states -> states.any { state -> state.inProgressOrNull() != null } }
                        .mapState(messageScope) { hasInProgress ->
                            when (hasInProgress) {
                                true -> tools
                                false -> llm
                            }
                        }
                }
                ?: MutableStateFlow(
                    DialogState.UserInput { messages ->
                        addUserInput(
                            after = lastMessage.timestamp,
                            messages = messages,
                        )
                    }
                )
        },
    )
}

private fun <D> StoredToolCall.toToolCall(
    scope: CoroutineScope,
    messageTimestamp: Instant,
    storage: DialogStorage<D>,
): ToolCall = ToolCall(
    toolId = toolId,
    arguments = arguments,
    state = state.mapState(scope) { state ->
        state.fold(
            ifInProgress = { progress ->
                ToolCallState.Executing(
                    progress = progress,
                    updateProgress = { state ->
                        storage.setToolState(
                            messageTimestamp = messageTimestamp,
                            callId = callId,
                            state = state,
                        )
                    },
                    complete = { result ->
                        storage.setToolState(
                            messageTimestamp = messageTimestamp,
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
    },
)
