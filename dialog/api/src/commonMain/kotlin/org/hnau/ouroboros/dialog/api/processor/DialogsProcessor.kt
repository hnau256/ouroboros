package org.hnau.ouroboros.dialog.api.processor

import arrow.core.NonEmptyList
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.kotlin.Timestamped
import org.hnau.ouroboros.dialog.api.DialogId
import org.hnau.ouroboros.dialog.api.message.DialogMessage

data class DialogSnapshot<D>(
    val state: D,
    val lastMessage: Timestamped<DialogMessage>,
)

data class DialogState<D>(
    val snapshot: DialogSnapshot<D>,
    val status: Status,
) {

    @Fold
    sealed interface Status {

        data object Success : Status

        data class Error(
            val error: Throwable,
            val retry: suspend () -> Unit,
        ) : Status
    }
}

inline fun <R, D> DialogState<D>.fold(
    ifSuccess: (snapshot: DialogSnapshot<D>) -> R,
    ifError: (error: Throwable, retry: suspend () -> Unit) -> R,
): R = status.fold(
    ifSuccess = { ifSuccess(snapshot) },
    ifError = { error, retry -> ifError(error, retry) },
)

class Dialog<D>(
    val state: StateFlow<DialogState<D>>,
)

class DialogsProcessor<D>(
    val active: StateFlow<Map<DialogId, Dialog<D>>>,
    val startDialog: suspend (
        state: D,
        initialMessages: NonEmptyList<DialogMessage>,
    ) -> DialogId,
    val appendMessage: suspend (
        dialogId: DialogId,
        message: DialogMessage,
    ) -> Unit,
)
