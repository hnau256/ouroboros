package org.hnau.bagent.dialog.api

import arrow.core.NonEmptyList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.bagent.dialog.api.message.RequestMessage
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.commons.gen.fold.annotations.Fold

interface ActiveDialogProcessor<S> {

    @Fold
    sealed interface State {

        data object LLM : State

        data class LLMFailed(
            val error: MarkDown,
            val retry: suspend () -> Unit,
        ) : State

        data object ToolsExecuting : State

        data class UserInput(
            val input: suspend (messages: NonEmptyList<RequestMessage>) -> Unit,
        ) : State
    }

    val terminate: StateFlow<(suspend () -> Unit)?>

    val state: StateFlow<Pair<S, State>>

    suspend fun getMessages(
        scope: CoroutineScope
    ): StateFlow<List<DialogMessage>>
}