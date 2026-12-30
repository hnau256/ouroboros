package org.hnau.ouroboros.dialog.api.storage

import org.hnau.commons.kotlin.Timestamped
import org.hnau.ouroboros.dialog.api.DialogId
import org.hnau.ouroboros.dialog.api.message.DialogMessage
import org.hnau.ouroboros.dto.user.UserId
import kotlin.time.Instant

data class DialogRecord(
    val state: String,
    val lastMessage: Timestamped<DialogMessage>?,
)

data class DialogMessageUpdate(
    val timestamp: Instant,
    val message: DialogMessage,
)

class DialogStorage(
    val readDialogRecords: suspend (
        userId: UserId,
    ) -> Map<DialogId, DialogRecord>,
    val readDialogRecord: suspend (
        userId: UserId,
        dialogId: DialogId,
    ) -> DialogRecord?,
    val readMessages: suspend (
        dialogId: DialogId,
    ) -> List<Timestamped<DialogMessage>>,
    val createDialog: suspend (
        userId: UserId,
        dialogId: DialogId,
        state: String,
        initialMessages: List<DialogMessage>,
    ) -> List<Timestamped<DialogMessage>>,
    val appendMessage: suspend (
        dialogId: DialogId,
        message: DialogMessage,
    ) -> Timestamped<DialogMessage>,
    val updateDialog: suspend (
        dialogId: DialogId,
        state: String,
        messageUpdate: DialogMessageUpdate?,
    ) -> Unit,
)
