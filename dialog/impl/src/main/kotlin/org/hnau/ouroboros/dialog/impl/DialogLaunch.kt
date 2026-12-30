package org.hnau.ouroboros.dialog.impl

import arrow.core.Either
import arrow.core.NonEmptyList
import arrow.core.left
import arrow.core.raise.either
import arrow.core.right
import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonElement
import org.hnau.commons.kotlin.Timestamped
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.ouroboros.dialog.api.DialogId
import org.hnau.ouroboros.dialog.api.DialogJson
import org.hnau.ouroboros.dialog.api.ToolCallId
import org.hnau.ouroboros.dialog.api.handler.DialogHandler
import org.hnau.ouroboros.dialog.api.message.AssistantPart
import org.hnau.ouroboros.dialog.api.message.DialogMessage
import org.hnau.ouroboros.dialog.api.message.DialogToolResult
import org.hnau.ouroboros.dialog.api.message.fold
import org.hnau.ouroboros.dialog.api.message.foldRaw
import org.hnau.ouroboros.dialog.api.processor.DialogSnapshot
import org.hnau.ouroboros.dialog.api.storage.DialogMessageUpdate
import org.hnau.ouroboros.dialog.api.storage.DialogStorage
import org.hnau.ouroboros.dialog.api.tool.StateToolResult
import org.hnau.ouroboros.dialog.api.tool.fold
import org.hnau.ouroboros.dialog.api.transport.DialogError
import org.hnau.ouroboros.dialog.api.transport.DialogTransport
import kotlin.time.Instant

internal class DialogLaunch<D>(
    private val dialogId: DialogId,
    private val handler: DialogHandler<D>,
    private val transport: DialogTransport,
    private val storage: DialogStorage,
    private val maxIterations: Int,
    private val initialSnapshot: DialogSnapshot<D>,
    private val onSnapshot: (DialogSnapshot<D>) -> Unit,
) {

    suspend fun execute(): Either<DialogError, DialogSnapshot<D>> = either {
        var dialog = initialSnapshot
        while (true) {
            val lastMessage = dialog.lastMessage
            if (lastMessage == null) {
                break
            }
            if (!lastMessage.value.isActive()) {
                break
            }
            dialog = lastMessage.value.fold(
                ifRequest = { _, _ ->
                    requestLlm(dialog)
                },
                ifAssistant = { parts ->
                    processAssistantParts(
                        dialog = dialog,
                        parts = parts,
                    )
                },
            ).bind()
        }
        dialog
    }

    private suspend fun requestLlm(
        dialog: DialogSnapshot<D>,
    ): Either<DialogError, DialogSnapshot<D>> {
        val messages = storage.readMessages(dialogId)
        if (messages.size >= maxIterations) {
            val terminalMessage = storage.appendMessage(
                dialogId,
                DialogMessage.Assistant(parts = emptyList()),
            )
            val completedDialog = DialogSnapshot(
                state = dialog.state,
                lastMessage = terminalMessage,
            )
            setSnapshot(completedDialog)
            return completedDialog.right()
        }
        val tools = handler.tools(dialog.state)
        val result = transport.request(
            messages.map(Timestamped<DialogMessage>::value),
            tools.map { tool -> tool.description },
        )
        return result.fold(
            ifLeft = { error -> error.left() },
            ifRight = { assistant ->
                val timestampedAssistant = storage.appendMessage(
                    dialogId,
                    assistant,
                )
                val updatedDialog = DialogSnapshot(
                    state = dialog.state,
                    lastMessage = timestampedAssistant,
                )
                setSnapshot(updatedDialog)
                updatedDialog.right()
            },
        )
    }

    private suspend fun processAssistantParts(
        dialog: DialogSnapshot<D>,
        parts: List<AssistantPart>,
    ): Either<DialogError, DialogSnapshot<D>> {
        val toolCalls = parts
            .mapNotNull(AssistantPart::toolCallOrNull)
            .toNonEmptyListOrNull()
        if (toolCalls == null) {
            setSnapshot(dialog)
            return dialog.right()
        }
        val pendingToolCalls = toolCalls
            .filter { toolCall -> toolCall.result == null }
            .toNonEmptyListOrNull()
        if (pendingToolCalls == null) {
            return requestLlm(dialog)
        }
        return executeTools(
            dialog = dialog,
            assistantParts = parts,
            pendingToolCalls = pendingToolCalls,
        ).right()
    }

    private suspend fun executeTools(
        dialog: DialogSnapshot<D>,
        assistantParts: List<AssistantPart>,
        pendingToolCalls: NonEmptyList<AssistantPart.ToolCall>,
    ): DialogSnapshot<D> {
        val lastMessage = dialog.lastMessage ?: return dialog
        val assistantTimestamp = lastMessage.timestamp
        val assistantMessage = DialogMessage.Assistant(parts = assistantParts)
        val tools = handler.tools(dialog.state)
        val toolsById = tools.associateBy { tool -> tool.description.id }
        val classifiedCalls = pendingToolCalls.fold(
            initial = ClassifiedCalls<D>(
                stateless = emptyList(),
                stateBased = emptyList(),
                immediateResults = emptyMap(),
            ),
        ) { current, call ->
            val tool = toolsById[call.toolId]
            if (tool == null) {
                return@fold current.copy(
                    immediateResults = current.immediateResults + (
                        call.callId to DialogToolResult(
                            content = "Tool \"${call.toolId.value}\" is not available.",
                            isError = true,
                        )
                    ),
                )
            }
            tool.execution.fold(
                ifStatelessToolExecution = { execute ->
                    current.copy(
                        stateless = current.stateless + StatelessCall(
                            call = call,
                            execute = execute,
                        ),
                    )
                },
                ifStateBasedToolExecution = { execute ->
                    current.copy(
                        stateBased = current.stateBased + StateBasedCall(
                            call = call,
                            execute = execute,
                        ),
                    )
                },
            )
        }
        var currentDialog = dialog
        var currentAssistant = assistantMessage
        coroutineScope {
            val statelessDeferred = classifiedCalls.stateless.associate { entry ->
                entry.call.callId to async {
                    executeStateless(
                        execute = entry.execute,
                        call = entry.call,
                    )
                }
            }
            classifiedCalls.stateBased.forEach { entry ->
                val toolResult = entry.execute(
                    currentDialog.state,
                    entry.call.arguments,
                )
                    .fold(
                        onSuccess = { result ->
                            currentDialog = currentDialog.copy(state = result.newState)
                            DialogToolResult(
                                content = result.output,
                                isError = false,
                            )
                        },
                        onFailure = { error ->
                            DialogToolResult(
                                content = error.message ?: error::class.simpleName ?: "Tool execution failed",
                                isError = true,
                            )
                        },
                    )
                currentAssistant = currentAssistant.withToolResult(
                    callId = entry.call.callId,
                    result = toolResult,
                )
                currentDialog = persistAssistant(
                    dialog = currentDialog,
                    assistant = currentAssistant,
                    timestamp = assistantTimestamp,
                )
            }
            val statelessResults = classifiedCalls.immediateResults +
                statelessDeferred.mapValues { (_, deferred) -> deferred.await() }
            if (statelessResults.entries.toNonEmptyListOrNull() != null) {
                currentAssistant = statelessResults.entries.fold(currentAssistant) { message, entry ->
                    message.withToolResult(
                        callId = entry.key,
                        result = entry.value,
                    )
                }
                currentDialog = persistAssistant(
                    dialog = currentDialog,
                    assistant = currentAssistant,
                    timestamp = assistantTimestamp,
                )
            }
        }
        return currentDialog
    }

    private suspend fun executeStateless(
        execute: suspend (arguments: JsonElement) -> Result<String>,
        call: AssistantPart.ToolCall,
    ): DialogToolResult = execute(call.arguments)
        .fold(
            onSuccess = { output ->
                DialogToolResult(
                    content = output,
                    isError = false,
                )
            },
            onFailure = { error ->
                DialogToolResult(
                    content = error.message ?: error::class.simpleName ?: "Tool execution failed",
                    isError = true,
                )
            },
        )

    private suspend fun persistAssistant(
        dialog: DialogSnapshot<D>,
        assistant: DialogMessage.Assistant,
        timestamp: Instant,
    ): DialogSnapshot<D> {
        storage.updateDialog(
            dialogId,
            encodeState(dialog.state),
            DialogMessageUpdate(
                timestamp = timestamp,
                message = assistant,
            ),
        )
        val updatedDialog = dialog.copy(
            lastMessage = Timestamped(
                timestamp = timestamp,
                value = assistant,
            ),
        )
        setSnapshot(updatedDialog)
        return updatedDialog
    }

    private fun setSnapshot(
        snapshot: DialogSnapshot<D>,
    ) {
        onSnapshot(snapshot)
    }

    private fun encodeState(
        state: D,
    ): String = DialogJson.encodeToString(handler.stateSerializer, state)
}

private data class ClassifiedCalls<D>(
    val stateless: List<StatelessCall<D>>,
    val stateBased: List<StateBasedCall<D>>,
    val immediateResults: Map<ToolCallId, DialogToolResult>,
)

private data class StatelessCall<D>(
    val call: AssistantPart.ToolCall,
    val execute: suspend (arguments: JsonElement) -> Result<String>,
)

private data class StateBasedCall<D>(
    val call: AssistantPart.ToolCall,
    val execute: suspend (
        state: D,
        arguments: JsonElement,
    ) -> Result<StateToolResult<D, String>>,
)

private fun DialogMessage.Assistant.withToolResult(
    callId: ToolCallId,
    result: DialogToolResult,
): DialogMessage.Assistant = copy(
    parts = parts.map { part ->
        part.foldRaw(
            ifText = { part },
            ifReasoning = { part },
            ifToolCall = { call ->
                (call.callId == callId).foldBoolean(
                    ifTrue = { call.copy(result = result) },
                    ifFalse = { part },
                )
            },
        )
    },
)
