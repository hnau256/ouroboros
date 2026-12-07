package org.hnau.bagent.dialog.impl

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.hnau.bagent.dialog.api.ActiveDialogProcessor
import org.hnau.bagent.dialog.api.DialogMessage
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

    private val step: StateFlow<DialogStep> = storage
        .lastMessage
        .mapState(scope) { lastMessage -> lastMessage.toDialogStep() }

    override val description: D
        get() = storage.description

    override val state: StateFlow<ActiveDialogProcessor.State> = step
        .mapWithScope(scope) { stepScope, step ->
            step.fold(
                ifLLM = {
                    stepScope
                        .handleLLM(storage, dependencies)
                        .mapState(stepScope) { failure ->
                            failure
                                ?.let { failure -> ActiveDialogProcessor.State.LLMFailed(failure.error, failure.retry) }
                                ?: ActiveDialogProcessor.State.LLM
                        }
                },
                ifTools = { _, calls ->
                    stepScope.handleTools(calls, storage, dependencies)
                    MutableStateFlow(ActiveDialogProcessor.State.ToolsExecuting)
                },
                ifUserInput = { messageIndex ->
                    MutableStateFlow(
                        ActiveDialogProcessor.State.UserInput { messages ->
                            storage.addUserInput(
                                afterIndex = messageIndex,
                                messages = messages,
                            )
                        }
                    )
                },
            )
        }
        .flatMapState(scope) { state -> state }

    override suspend fun getMessages(
        scope: CoroutineScope,
    ): StateFlow<List<DialogMessage>> = storage
        .messages
        .map { messages ->
            val tools = dependencies.getTools(storage.description)
            messages.map { message -> message.toDialogMessage(tools) }
        }
        .stateIn(scope)
}
