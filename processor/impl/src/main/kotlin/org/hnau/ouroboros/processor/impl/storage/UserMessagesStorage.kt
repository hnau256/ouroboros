package org.hnau.ouroboros.processor.impl.storage

import org.hnau.commons.kotlin.Timestamped
import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.processor.api.message.MessageToUser
import org.hnau.ouroboros.processor.api.storage.MessagesStorage
import kotlin.time.Instant

internal data class UserMessagesStorage(
    val initialMessages: List<Timestamped<MessageToUser>>,
    val addToDB: suspend (Timestamped<MessageToUser>) -> Unit,
    val markAllAsReadInDB: suspend () -> Unit,
    val markAsRead: suspend (Instant) -> Unit,
)

internal suspend fun MessagesStorage.bind(
    userId: UserId,
): UserMessagesStorage = UserMessagesStorage(
    initialMessages = readUnread(userId),
    addToDB = { message -> addToDB(userId, message) },
    markAllAsReadInDB = { markAllAsReadInDB(userId) },
    markAsRead = { timestamp -> markAsRead(userId, timestamp) },
)
