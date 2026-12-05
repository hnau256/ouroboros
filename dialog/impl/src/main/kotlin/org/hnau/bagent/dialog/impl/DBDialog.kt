package org.hnau.bagent.dialog.impl

import arrow.core.NonEmptyList
import arrow.core.nonEmptyListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.db.utils.inTransaction
import org.hnau.bagent.dialog.api.ActiveDialogProcessor
import org.hnau.bagent.dialog.api.DialogId
import org.hnau.bagent.dialog.api.DialogMessage
import org.hnau.bagent.dialog.api.llm.LLMAnswerPart
import org.hnau.bagent.dialog.api.llm.LLMMessage
import org.hnau.bagent.dialog.api.llm.ToolDescriptor
import org.hnau.bagent.dialog.api.message.Message
import org.hnau.bagent.dialog.api.tool.DialogTool
import org.hnau.bagent.dialog.api.tool.ToolCallId
import org.hnau.bagent.dialog.api.tool.ToolId
import org.hnau.bagent.dialog.impl.utils.DBMessage
import org.hnau.bagent.dialog.impl.utils.DBToolState
import org.hnau.bagent.dialog.impl.utils.DialogJson
import org.hnau.bagent.dialog.impl.utils.toDialogMessage
import org.hnau.bagent.dialog.impl.utils.toLLMMessages
import org.hnau.bagent.dialog.impl.utils.createInitialStateJson
import org.hnau.bagent.dialog.impl.utils.executeJson
import org.hnau.bagent.dialog.impl.utils.reduceDialogState
import org.hnau.bagent.dialog.impl.utils.saveDialogMessage
import org.hnau.bagent.dialog.impl.utils.toDescriptor
import org.hnau.bagent.dialog.impl.utils.updateDialogState
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.mapState

internal class DBDialog<S>(
    private val id: DialogId,
    initialState: S,
    initialMessages: NonEmptyList<DBMessage>,
    private val dependencies: Dependencies<S>,
    private val terminateDialog: suspend () -> Unit,
) : ActiveDialogProcessor<S> {

    class Dependencies<S>(
        val dbAccessor: DBAccessor,
        val stateSerializer: KSerializer<S>,
        val llm: suspend (messages: List<LLMMessage>, tools: List<ToolDescriptor>) -> NonEmptyList<LLMAnswerPart>,
        val getToolsForDialog: suspend (S) -> List<KeyValue<ToolId, DialogTool<S, *, *, *>>>,
        val getIsDialogTerminatable: (S) -> Boolean,
    )

    private val writeMutex = Mutex()

    private val messages: MutableStateFlow<List<DBMessage>> =
        MutableStateFlow(initialMessages)

    override val state: StateFlow<Pair<S, ActiveDialogProcessor.State<S>>>
        field = MutableStateFlow<Pair<S, ActiveDialogProcessor.State<S>>>(
            initialState to ActiveDialogProcessor.State.LLM
        )

    override val terminate: StateFlow<(suspend () -> Unit)?>
        field = MutableStateFlow(calcTerminate(initialState))

    private fun calcTerminate(
        dialogState: S,
    ): (suspend () -> Unit)? = terminateDialog.takeIf {
        dependencies.getIsDialogTerminatable(dialogState)
    }

    private fun updateState(
        transform: (Pair<S, ActiveDialogProcessor.State<S>>) -> Pair<S, ActiveDialogProcessor.State<S>>,
    ) {
        val newState = state.updateAndGet(transform)
        terminate.value = calcTerminate(newState.first)
    }

    override suspend fun getMessages(
        scope: CoroutineScope,
    ): StateFlow<List<DialogMessage>> = messages.mapState(scope) { messages ->
        messages.map(DBMessage::toDialogMessage)
    }

    suspend fun run(): Nothing {
        while (true) {
            step()
        }
    }

    private suspend fun step() {
        val lastMessage = messages.value.last()
        if (lastMessage !is DBMessage.Assistant) {
            return askLLM()
        }
        val tools = lastMessage.parts.filterIsInstance<DBMessage.Assistant.Part.Tool>()
        if (tools.isEmpty()) {
            return awaitUserInput()
        }
        val inProgress = tools.filter { tool -> tool.state is DBToolState.InProgress }
        when (inProgress.isEmpty()) {
            true -> askLLM()
            false -> executeTools(inProgress)
        }
    }

    private fun setPhase(
        phase: ActiveDialogProcessor.State<S>,
    ) {
        updateState { (dialogState, _) -> dialogState to phase }
    }

    private suspend fun getTools(): Map<ToolId, DialogTool<S, *, *, *>> = dependencies
        .getToolsForDialog(state.value.first)
        .associate { (toolId, tool) -> toolId to tool }

    private suspend fun askLLM() {
        setPhase(ActiveDialogProcessor.State.LLM)
        val tools = getTools()
        val answer = try {
            dependencies.llm(
                messages.value.flatMap(DBMessage::toLLMMessages),
                tools.map { (toolId, dialogTool) -> dialogTool.tool.toDescriptor(toolId) },
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            nonEmptyListOf(
                LLMAnswerPart.Text(
                    message = Message(error.message ?: error::class.simpleName.orEmpty()),
                )
            )
        }
        appendMessage(
            DBMessage.Assistant(
                parts = answer.map { part -> part.toDBPart(tools) },
            )
        )
    }

    private fun LLMAnswerPart.toDBPart(
        tools: Map<ToolId, DialogTool<S, *, *, *>>,
    ): DBMessage.Assistant.Part = when (this) {
        is LLMAnswerPart.Text -> DBMessage.Assistant.Part.Text(
            message = message,
        )

        is LLMAnswerPart.Reasoning -> DBMessage.Assistant.Part.Reasoning(
            reasoning = reasoning,
        )

        is LLMAnswerPart.ToolCall -> DBMessage.Assistant.Part.Tool(
            callId = callId,
            id = toolId,
            arguments = arguments,
            state = when (val tool = tools[toolId]) {
                null -> errorResult("Unknown tool: ${toolId.id}")
                else -> try {
                    DBToolState.InProgress(
                        state = tool.tool.createInitialStateJson(arguments),
                    )
                } catch (error: Exception) {
                    errorResult("Invalid arguments: ${error.message}")
                }
            },
        )
    }

    private suspend fun executeTools(
        inProgress: List<DBMessage.Assistant.Part.Tool>,
    ) {
        setPhase(ActiveDialogProcessor.State.ToolsExecuting)
        val tools = getTools()
        coroutineScope {
            inProgress.forEach { part ->
                launch {
                    executeTool(
                        part = part,
                        tools = tools,
                    )
                }
            }
        }
    }

    private suspend fun executeTool(
        part: DBMessage.Assistant.Part.Tool,
        tools: Map<ToolId, DialogTool<S, *, *, *>>,
    ) {
        val initialState = (part.state as DBToolState.InProgress).state
        val result = when (val tool = tools[part.id]?.tool) {
            null -> errorResult("Unknown tool: ${part.id.id}")
            else -> try {
                DBToolState.Result(
                    type = DBToolState.Result.Type.Success(
                        result = tool.executeJson(
                            arguments = part.arguments,
                            initialState = initialState,
                            onStateChanged = { newState ->
                                updateToolState(part.callId, DBToolState.InProgress(newState), tools)
                            },
                        ),
                    ),
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                errorResult(error.message ?: error::class.simpleName.orEmpty())
            }
        }
        updateToolState(part.callId, result, tools)
    }

    private suspend fun awaitUserInput() {
        val received = CompletableDeferred<Unit>()
        setPhase(
            ActiveDialogProcessor.State.UserInput { input ->
                writeMutex.withLock {
                    if (received.isCompleted) {
                        return@withLock
                    }
                    val newState = input.updateState(state.value.first)
                    val newMessages = input.messages.map(DBMessage::Request)
                    val firstIndex = messages.value.size
                    dependencies.dbAccessor.withConnection { connection ->
                        connection.inTransaction {
                            updateDialogState(
                                id = id,
                                state = DialogJson.encodeToString(dependencies.stateSerializer, newState),
                            )
                            newMessages.forEachIndexed { offset, message ->
                                saveDialogMessage(
                                    id = id,
                                    index = firstIndex + offset,
                                    message = message,
                                )
                            }
                        }
                    }
                    messages.value += newMessages
                    updateState { newState to ActiveDialogProcessor.State.LLM }
                    received.complete(Unit)
                }
            }
        )
        received.await()
    }

    private suspend fun appendMessage(
        message: DBMessage,
    ) {
        writeMutex.withLock {
            val index = messages.value.size
            saveMessage(index, message)
            messages.value += message
        }
    }

    private suspend fun updateToolState(
        callId: ToolCallId,
        toolState: DBToolState,
        tools: Map<ToolId, DialogTool<S, *, *, *>>,
    ) {
        writeMutex.withLock {
            val current = messages.value
            val index = current.lastIndex
            val lastMessage = current[index] as DBMessage.Assistant
            val updated = lastMessage.copy(
                parts = lastMessage.parts.map { part ->
                    when {
                        part is DBMessage.Assistant.Part.Tool && part.callId == callId -> part.copy(state = toolState)
                        else -> part
                    }
                }
            )
            val newDialogState = updated
                .takeIf { message -> message.isAllToolsCompleted() }
                ?.reduceDialogState(
                    dialogState = state.value.first,
                    tools = tools,
                )
            dependencies.dbAccessor.withConnection { connection ->
                connection.inTransaction {
                    saveDialogMessage(
                        id = id,
                        index = index,
                        message = updated,
                    )
                    newDialogState?.let { newDialogState ->
                        updateDialogState(
                            id = id,
                            state = DialogJson.encodeToString(dependencies.stateSerializer, newDialogState.value),
                        )
                    }
                }
            }
            messages.value = current.dropLast(1) + updated
            newDialogState?.let { newDialogState ->
                updateState { (_, phase) -> newDialogState.value to phase }
            }
        }
    }

    private fun DBMessage.Assistant.reduceDialogState(
        dialogState: S,
        tools: Map<ToolId, DialogTool<S, *, *, *>>,
    ): Box<S> = Box(
        parts
            .filterIsInstance<DBMessage.Assistant.Part.Tool>()
            .fold(dialogState) { dialogState, part ->
                val success = (part.state as? DBToolState.Result)?.type as? DBToolState.Result.Type.Success
                val tool = tools[part.id]
                when {
                    success == null || tool == null -> dialogState
                    else -> tool.reduceDialogState(dialogState, success.result)
                }
            }
    )

    private class Box<T>(
        val value: T,
    )

    private suspend fun saveMessage(
        index: Int,
        message: DBMessage,
    ) {
        dependencies.dbAccessor.withConnection { connection ->
            connection.saveDialogMessage(
                id = id,
                index = index,
                message = message,
            )
        }
    }
}

private fun DBMessage.Assistant.isAllToolsCompleted(): Boolean = parts
    .filterIsInstance<DBMessage.Assistant.Part.Tool>()
    .none { part -> part.state is DBToolState.InProgress }

private fun errorResult(
    error: String,
): DBToolState.Result = DBToolState.Result(
    type = DBToolState.Result.Type.Error(
        error = error,
    ),
)
