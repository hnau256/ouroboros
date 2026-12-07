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
import org.hnau.bagent.dialog.impl.handlers.LLMFailure
import org.hnau.bagent.dialog.impl.handlers.handleLLM
import org.hnau.bagent.dialog.impl.handlers.handleTools
import org.hnau.bagent.dialog.impl.storage.DialogStorage
import org.hnau.bagent.dialog.impl.utils.toDialogMessage
import org.hnau.bagent.dialog.impl.utils.toTools
import org.hnau.commons.kotlin.coroutines.flow.state.combineState
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapState
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope

internal class DBDialog<S>(
    scope: CoroutineScope,
    private val storage: DialogStorage<S>,
    private val dependencies: DialogDependencies<S>,
    terminateDialog: suspend () -> Unit,
) : ActiveDialogProcessor<S> {

    private val step: StateFlow<DialogStep> = storage
        .record
        .mapState(scope) { record -> record.lastMessage.toDialogStep() }

    private val llmFailure: StateFlow<LLMFailure?> = step
        .mapWithScope(scope) { stepScope, step ->
            when (step) {
                is DialogStep.LLM -> stepScope.handleLLM(storage, dependencies)
                is DialogStep.Tools, is DialogStep.UserInput -> NoFailure
            }
        }
        .flatMapState(scope) { failure -> failure }

    init {
        scope.handleTools(
            calls = step.mapState(scope) { step -> (step as? DialogStep.Tools)?.calls.orEmpty() },
            storage = storage,
            dependencies = dependencies,
        )
    }

    override val state: StateFlow<Pair<S, ActiveDialogProcessor.State<S>>> = combineState(
        scope = scope,
        first = storage.record,
        second = llmFailure,
    ) { record, failure ->
        record.state to record.lastMessage.toDialogStep().toState(failure)
    }

    override val terminate: StateFlow<(suspend () -> Unit)?> = state
        .mapState(scope) { (dialogState, _) ->
            terminateDialog.takeIf { dependencies.getIsDialogTerminatable(dialogState) }
        }

    override suspend fun getMessages(
        scope: CoroutineScope,
    ): StateFlow<List<DialogMessage>> = combine(
        storage.messages,
        storage
            .record
            .map { record -> record.state }
            .distinctUntilChanged()
            .map { dialogState -> dependencies.getTools(dialogState).toTools() },
    ) { messages, tools ->
        messages.map { message -> message.toDialogMessage(tools) }
    }.stateIn(scope)

    private fun DialogStep.toState(
        failure: LLMFailure?,
    ): ActiveDialogProcessor.State<S> = when (this) {
        is DialogStep.LLM -> failure
            ?.let { failure -> ActiveDialogProcessor.State.LLMFailed(failure.error, failure.retry) }
            ?: ActiveDialogProcessor.State.LLM

        is DialogStep.Tools -> ActiveDialogProcessor.State.ToolsExecuting
        is DialogStep.UserInput -> ActiveDialogProcessor.State.UserInput { input ->
            storage.addUserInput(
                afterIndex = messageIndex,
                messages = input.messages,
                updateState = input.updateState,
            )
        }
    }

    companion object {

        private val NoFailure: StateFlow<LLMFailure?> = MutableStateFlow(null)
    }
}
