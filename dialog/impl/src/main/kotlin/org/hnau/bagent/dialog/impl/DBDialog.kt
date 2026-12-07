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
import org.hnau.bagent.dialog.impl.utils.toToolsMap
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.foldNullable
import org.hnau.commons.kotlin.lazy.AsyncLazy

internal class DBDialog<D>(
    scope: CoroutineScope,
    private val storage: DialogStorage<D>,
    private val environment: DialogEnvironment<D>,
) : ActiveDialogProcessor {

    private val tools: AsyncLazy<Map<ToolId, ToolDefinition<*, *, *, *, *>>> = AsyncLazy {
        environment.getToolsForDialog(storage.description).toToolsMap()
    }

    override val state: StateFlow<ActiveDialogProcessor.State> = storage
        .dialogState(scope)
        .flatMapWithScope(scope) { stateScope, dialogState ->
            dialogState.fold(
                ifLLM = { addAnswer ->
                    stateScope
                        .handleLLM(
                            addAnswer = addAnswer,
                            messages = storage.messages,
                            getTools = tools::get,
                            llm = environment.llm,
                        )
                        .mapState(stateScope) { failure ->
                            failure.foldNullable(
                                ifNull = { ActiveDialogProcessor.State.LLM },
                                ifNotNull = { failure ->
                                    ActiveDialogProcessor.State.LLMFailed(
                                        error = failure.error,
                                        retry = failure.retry
                                    )
                                },
                            )
                        }
                },
                ifTools = { calls ->
                    stateScope.handleTools(
                        calls = calls,
                        getTools = tools::get,
                    )
                    MutableStateFlow(ActiveDialogProcessor.State.ToolsExecuting)
                },
                ifUserInput = { addInput, terminate ->
                    MutableStateFlow(ActiveDialogProcessor.State.UserInput(addInput, terminate))
                },
            )
        }

    override suspend fun getMessages(
        scope: CoroutineScope,
    ): StateFlow<List<DialogMessage>> = storage
        .messages
        .map { messages ->
            val tools = tools.get()
            messages.map { message -> message.toDialogMessage(tools) }
        }
        .stateIn(scope)
}
