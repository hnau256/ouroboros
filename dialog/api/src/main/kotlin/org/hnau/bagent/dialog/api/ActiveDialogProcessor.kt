package org.hnau.bagent.dialog.api

import arrow.core.NonEmptyList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.bagent.dialog.api.message.RequestMessage
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.commons.gen.fold.annotations.Fold

interface ActiveDialogProcessor<S> {

    @Fold
    sealed interface State<out S> {

        data object LLM : State<Nothing>

        data class LLMFailed(
            val error: MarkDown,
            val retry: suspend () -> Unit,
        ) : State<Nothing>

        data object ToolsExecuting : State<Nothing>

        data class UserInput<S>(
            val input: suspend (Result<S>) -> Unit,
        ) : State<S> {

            data class Result<S>(
                val messages: NonEmptyList<RequestMessage>,
                val updateState: (S) -> S,
            )
        }
    }

    val terminate: StateFlow<(suspend () -> Unit)?>

    val state: StateFlow<Pair<S, State<S>>>

    suspend fun getMessages(
        scope: CoroutineScope
    ): StateFlow<List<DialogMessage>>
}