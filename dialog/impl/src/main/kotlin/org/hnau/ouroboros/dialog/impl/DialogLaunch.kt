package org.hnau.ouroboros.dialog.impl

import arrow.core.NonEmptyList
import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonElement
import org.hnau.commons.kotlin.Timestamped
import org.hnau.commons.kotlin.coroutines.runCatchingCancellable
import org.hnau.commons.kotlin.foldBoolean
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
import org.hnau.ouroboros.dialog.api.storage.DialogState
import org.hnau.ouroboros.dialog.api.tool.DialogTool
import org.hnau.ouroboros.dialog.api.tool.DialogToolDescription
import org.hnau.ouroboros.dialog.api.tool.StateToolResult
import org.hnau.ouroboros.dialog.api.tool.fold
import org.hnau.ouroboros.dialog.api.transport.DialogTransport
import kotlin.time.Instant

internal class DialogLaunch<D>(
    private val handler: DialogHandler<D>,
    private val transport: DialogTransport,
    private val storage: BoundDialogStorage,
    private val maxIterations: Int,
    private val readSnapshot: () -> DialogSnapshot<D>,
    private val onSnapshot: (DialogSnapshot<D>) -> Unit,
) {

    suspend fun execute(): Result<Unit> {
        while (true) {
            val dialog = readSnapshot()
            val lastMessage = dialog.lastMessage
            if (!lastMessage.value.isActive()) {
                return Result.success(Unit)
            }
            val stepResult = lastMessage.value.fold(
                ifRequest = { _, _ ->
                    requestLlm(dialog)
                },
                ifAssistant = { parts ->
                    processAssistantParts(
                        dialog = dialog,
                        parts = parts,
                    )
                },
            )
            val error = stepResult.exceptionOrNull()
            if (error != null) {
                return Result.failure(error)
            }
        }
    }

    private suspend fun requestLlm(
        dialog: DialogSnapshot<D>,
    ): Result<Unit> {
        val messages = storage.readMessages()
        if (messages.size >= maxIterations) {
            val terminalMessage = storage.appendMessage(
                DialogMessage.Assistant(parts = emptyList()),
            )
            setSnapshot(
                DialogSnapshot(
                    state = dialog.state,
                    lastMessage = terminalMessage,
                )
            )
            return Result.success(Unit)
        }
        val tools = handler.tools(dialog.state)
        val result = transport.request(
            messages.map(Timestamped<DialogMessage>::value),
            tools.map { tool -> tool.toDescription() },
        )
        return result.map { assistant ->
            val timestampedAssistant = storage.appendMessage(assistant)
            setSnapshot(
                DialogSnapshot(
                    state = dialog.state,
                    lastMessage = timestampedAssistant,
                )
            )
        }
    }

    private suspend fun processAssistantParts(
        dialog: DialogSnapshot<D>,
        parts: List<AssistantPart>,
    ): Result<Unit> {
        val toolCalls = parts
            .mapNotNull(AssistantPart::toolCallOrNull)
            .toNonEmptyListOrNull()
        if (toolCalls == null) {
            setSnapshot(dialog)
            return Result.success(Unit)
        }
        val pendingToolCalls = toolCalls
            .filter { toolCall -> toolCall.result == null }
            .toNonEmptyListOrNull()
        if (pendingToolCalls == null) {
            return requestLlm(dialog)
        }
        val updatedDialog = executeTools(
            dialog = dialog,
            assistantParts = parts,
            pendingToolCalls = pendingToolCalls,
        )
        setSnapshot(updatedDialog)
        return Result.success(Unit)
    }

    private suspend fun executeTools(
        dialog: DialogSnapshot<D>,
        assistantParts: List<AssistantPart>,
        pendingToolCalls: NonEmptyList<AssistantPart.ToolCall>,
    ): DialogSnapshot<D> {
        val assistantTimestamp = dialog.lastMessage.timestamp
        val assistantMessage = DialogMessage.Assistant(parts = assistantParts)
        val tools = handler.tools(dialog.state)
        val toolsById = tools.associateBy { tool -> tool.id }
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
            tool.addCall(
                call = call,
                current = current,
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
    ): DialogState = DialogState(
        raw = DialogJson.encodeToJsonElement(handler.stateSerializer, state),
    )
}

private suspend fun <D, A, R> executeStatelessTool(
    tool: DialogTool<D, A, R>,
    execute: suspend (arguments: A) -> Result<R>,
    arguments: JsonElement,
): Result<String> = runCatchingCancellable {
    DialogJson.decodeFromJsonElement(tool.argumentsSerializer, arguments)
}.fold(
    onSuccess = { decodedArguments ->
        execute(decodedArguments)
            .mapCatching { result ->
                DialogJson.encodeToString(tool.resultSerializer, result)
            }
    },
    onFailure = { error -> Result.failure(error) },
)

private suspend fun <D, A, R> executeStateBasedTool(
    tool: DialogTool<D, A, R>,
    execute: suspend (
        state: D,
        arguments: A,
    ) -> Result<StateToolResult<D, R>>,
    state: D,
    arguments: JsonElement,
): Result<StateToolResult<D, String>> = runCatchingCancellable {
    DialogJson.decodeFromJsonElement(tool.argumentsSerializer, arguments)
}.fold(
    onSuccess = { decodedArguments ->
        execute(state, decodedArguments)
            .mapCatching { result ->
                StateToolResult(
                    newState = result.newState,
                    output = DialogJson.encodeToString(tool.resultSerializer, result.output),
                )
            }
    },
    onFailure = { error -> Result.failure(error) },
)

private fun DialogTool<*, *, *>.toDescription(): DialogToolDescription = DialogToolDescription(
    id = id,
    description = description,
    argumentsSerializer = argumentsSerializer,
)

private fun <D, A, R> DialogTool<D, A, R>.addCall(
    call: AssistantPart.ToolCall,
    current: ClassifiedCalls<D>,
): ClassifiedCalls<D> {
    val tool = this
    return execution.fold(
        ifStateless = { execute ->
            current.copy(
                stateless = current.stateless + StatelessCall(
                    call = call,
                    execute = { arguments ->
                        executeStatelessTool(
                            tool = tool,
                            execute = execute,
                            arguments = arguments,
                        )
                    },
                ),
            )
        },
        ifStateBased = { execute ->
            current.copy(
                stateBased = current.stateBased + StateBasedCall(
                    call = call,
                    execute = { state, arguments ->
                        executeStateBasedTool(
                            tool = tool,
                            execute = execute,
                            state = state,
                            arguments = arguments,
                        )
                    },
                ),
            )
        },
    )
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
