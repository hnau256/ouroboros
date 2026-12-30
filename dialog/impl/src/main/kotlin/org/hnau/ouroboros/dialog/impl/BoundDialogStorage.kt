package org.hnau.ouroboros.dialog.impl

import org.hnau.commons.kotlin.Timestamped
import org.hnau.ouroboros.dialog.api.DialogId
import org.hnau.ouroboros.dialog.api.message.DialogMessage
import org.hnau.ouroboros.dialog.api.storage.DialogMessageUpdate
import org.hnau.ouroboros.dialog.api.storage.DialogState
import org.hnau.ouroboros.dialog.api.storage.DialogStorage

internal data class BoundDialogStorage(
    val readMessages: suspend () -> List<Timestamped<DialogMessage>>,
    val appendMessage: suspend (
        message: DialogMessage,
    ) -> Timestamped<DialogMessage>,
    val updateDialog: suspend (
        state: DialogState,
        messageUpdate: DialogMessageUpdate?,
    ) -> Unit,
)

internal fun DialogStorage.bind(
    dialogId: DialogId,
): BoundDialogStorage = BoundDialogStorage(
    readMessages = { readMessages(dialogId) },
    appendMessage = { message ->
        appendMessage(dialogId, message)
    },
    updateDialog = { state, messageUpdate ->
        updateDialog(dialogId, state, messageUpdate)
    },
)
