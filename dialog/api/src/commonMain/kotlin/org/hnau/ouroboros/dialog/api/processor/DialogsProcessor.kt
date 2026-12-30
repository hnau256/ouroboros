package org.hnau.ouroboros.dialog.api.processor

import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.kotlin.Timestamped
import org.hnau.ouroboros.dialog.api.DialogId
import org.hnau.ouroboros.dialog.api.message.DialogMessage
import org.hnau.ouroboros.dialog.api.transport.DialogError

data class DialogSnapshot<D>(
    val state: D,
    val lastMessage: Timestamped<DialogMessage>?,
)

@Fold
sealed interface DialogState<D> {

    data class Success<D>(
        val snapshot: DialogSnapshot<D>,
    ) : DialogState<D>

    data class Error<D>(
        val error: DialogError,
        val retry: suspend () -> Unit,
    ) : DialogState<D>
}

class Dialog<D>(
    val state: StateFlow<DialogState<D>>,
)

class DialogsProcessor<D>(
    val active: StateFlow<Map<DialogId, Dialog<D>>>,
    val startDialog: suspend (
        state: D,
        initialMessages: List<DialogMessage>,
    ) -> DialogId,
    val appendMessage: suspend (
        dialogId: DialogId,
        message: DialogMessage,
    ) -> Unit,
)
