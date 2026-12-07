package org.hnau.bagent.dialog.impl

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.hnau.bagent.dialog.api.ActiveDialogProcessor
import org.hnau.bagent.dialog.api.DialogMessage
import org.hnau.bagent.dialog.impl.handlers.handleLLM
import org.hnau.bagent.dialog.impl.handlers.handleTools
import org.hnau.bagent.dialog.impl.storage.DialogStorage
import org.hnau.bagent.dialog.impl.utils.toDialogMessage
import org.hnau.commons.kotlin.coroutines.flow.state.combineState
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapState
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope

internal class DBDialog<S>(
    scope: CoroutineScope,
    private val storage: DialogStorage<S>,
    private val dependencies: DialogDependencies<S>,
) : ActiveDialogProcessor<S> {

    private val step: StateFlow<DialogStep> = storage
        .record
        .mapState(scope) { record -> record.lastMessage.toDialogStep() }

    private val processorState: StateFlow<ActiveDialogProcessor.State> = step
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

    override val state: StateFlow<Pair<S, ActiveDialogProcessor.State>> = combineState(
        scope = scope,
        first = storage.record,
        second = processorState,
    ) { record, processorState ->
        record.state to processorState
    }

    override suspend fun getMessages(
        scope: CoroutineScope,
    ): StateFlow<List<DialogMessage>> = combine(
        storage.messages,
        storage
            .record
            .map { record -> record.state }
            .distinctUntilChanged()
            .map { dialogState -> dependencies.getTools(dialogState) },
    ) { messages, tools ->
        messages.map { message -> message.toDialogMessage(tools) }
    }.stateIn(scope)
}
