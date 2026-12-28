package org.hnau.ouroboros.processor.api.storage

import org.hnau.commons.kotlin.Timestamped
import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.processor.api.message.MessageToUser
import kotlin.time.Instant

data class MessagesStorage(
    val readUnread: suspend (userId: UserId) -> List<Timestamped<MessageToUser>>,
    val addToDB: suspend (userId: UserId, message: Timestamped<MessageToUser>) -> Unit,
    val markAllAsReadInDB: suspend (userId: UserId) -> Unit,
    val markAsRead: suspend (userId: UserId, timestamp: Instant) -> Unit,
) {

    companion object
}
