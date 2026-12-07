package org.hnau.bagent.dialog.impl

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.hnau.bagent.dialog.api.ActiveDialogProcessor
import org.hnau.bagent.dialog.api.DialogMessage
import org.hnau.bagent.dialog.api.tool.ToolDefinition
import org.hnau.bagent.dialog.api.tool.ToolId
import org.hnau.bagent.dialog.impl.handlers.handleLLM
import org.hnau.bagent.dialog.impl.handlers.handleTools
import org.hnau.bagent.dialog.impl.storage.DialogStorage
import org.hnau.bagent.dialog.impl.utils.toDialogMessage
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapState
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope

internal class DBDialog<D>(
    scope: CoroutineScope,
    private val storage: DialogStorage<D>,
    private val dependencies: DialogDependencies<D>,
) : ActiveDialogProcessor<D> {

    override val description: D
        get() = storage.description

    private val getTools: suspend () -> Map<ToolId, ToolDefinition<*, *, *, *, *>> =
        { dependencies.getTools(storage.description) }

    override val state: StateFlow<ActiveDialogProcessor.State> = storage
        .dialogState(scope)
        .mapWithScope(scope) { stateScope, dialogState ->
            dialogState.fold(
                ifLLM = { addAnswer ->
                    stateScope
                        .handleLLM(
                            addAnswer = addAnswer,
                            messages = storage.messages,
                            getTools = getTools,
                            llm = dependencies.llm,
                        )
                        .mapState(stateScope) { failure ->
                            failure
                                ?.let { failure -> ActiveDialogProcessor.State.LLMFailed(failure.error, failure.retry) }
                                ?: ActiveDialogProcessor.State.LLM
                        }
                },
                ifTools = { calls ->
                    stateScope.handleTools(
                        calls = calls,
                        getTools = getTools,
                    )
                    MutableStateFlow(ActiveDialogProcessor.State.ToolsExecuting)
                },
                ifUserInput = { addInput ->
                    MutableStateFlow(ActiveDialogProcessor.State.UserInput(addInput))
                },
            )
        }
        .flatMapState(scope) { state -> state }

    override suspend fun getMessages(
        scope: CoroutineScope,
    ): StateFlow<List<DialogMessage>> = storage
        .messages
        .map { messages ->
            val tools = getTools()
            messages.map { message -> message.toDialogMessage(tools) }
        }
        .stateIn(scope)
}
