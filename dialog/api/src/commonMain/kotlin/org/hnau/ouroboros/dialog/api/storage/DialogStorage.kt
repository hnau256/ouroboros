package org.hnau.ouroboros.dialog.api.storage

import arrow.core.NonEmptyList
import kotlinx.serialization.json.JsonElement
import org.hnau.commons.kotlin.Timestamped
import org.hnau.ouroboros.dialog.api.DialogId
import org.hnau.ouroboros.dialog.api.message.DialogMessage
import org.hnau.ouroboros.dto.user.UserId
import kotlin.jvm.JvmInline
import kotlin.time.Instant

@JvmInline
value class DialogState(
    val raw: JsonElement,
)

data class DialogRecord(
    val state: DialogState,
    val lastMessage: Timestamped<DialogMessage>,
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
        state: DialogState,
        initialMessages: NonEmptyList<DialogMessage>,
    ) -> NonEmptyList<Timestamped<DialogMessage>>,
    val appendMessage: suspend (
        dialogId: DialogId,
        message: DialogMessage,
    ) -> Timestamped<DialogMessage>,
    val updateDialog: suspend (
        dialogId: DialogId,
        state: DialogState,
        messageUpdate: DialogMessageUpdate?,
    ) -> Unit,
)
