package org.hnau.ouroboros.processor.circle

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.Timestamped
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.ouroboros.db.ToolId
import org.hnau.ouroboros.db.message.insertMessageToUser
import org.hnau.ouroboros.db.message.markAllMessagesToUserAsRead
import org.hnau.ouroboros.db.message.readUnreadMessagesToUser
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.dto.message.MessageToUser
import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.dto.utils.toTimestampedMap
import org.hnau.ouroboros.processor.attension.AttentionType
import org.hnau.ouroboros.processor.circle.tool.SendMessageToUserTool
import org.hnau.ouroboros.processor.circle.tool.ToolInfo
import kotlin.time.Clock
import kotlin.time.Instant

class Mailbox internal constructor(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val factory: Factory

        fun sendMessageTool(
            send: suspend (MessageToUser) -> Unit,
        ): SendMessageToUserTool.Dependencies
    }

    val messages: StateFlow<List<Timestamped<MessageToUser>>> field =
    dependencies.factory.initialMessages.toMutableStateFlowAsInitial()

    suspend fun markAllAsRead() {
        dependencies.factory.markAllAsReadInDB()
        messages.update { emptyList() }
    }

    val attentions: StateFlow<Map<Instant, AttentionType.Message>> = messages.mapState(
        scope = scope,
    ) { messagesList ->
        messagesList
            .toTimestampedMap()
            .mapValues { timestampedMessage ->
                (val timestamp = key, val message = value) = timestampedMessage
                AttentionType.Message(
                    message = Timestamped(timestamp, message),
                    markAsRead = {
                        dependencies.factory.markAsRead(timestamp)
                        messages.update { messages ->
                            messages.filter { (val itemTimestamp = timestamp) ->
                                itemTimestamp != timestamp
                            }
                        }
                    }
                )
            }
    }

    val tools: List<KeyValue<ToolId, ToolInfo<*, *>>> = listOf(
        KeyValue(
            key = SendMessageToUserTool.id,
            value = SendMessageToUserTool.create(
                dependencies = dependencies.sendMessageTool(
                    send = ::send,
                ),
            ),
        ),
    )

    suspend fun send(
        message: MessageToUser,
    ) {
        val timestampedMessage = Timestamped(
            timestamp = Clock.System.now(),
            value = message,
        )
        dependencies.factory.addToDB(timestampedMessage)
        messages.update { currentMessages -> currentMessages + timestampedMessage }
    }

    data class Factory(
        val initialMessages: List<Timestamped<MessageToUser>>,
        val addToDB: suspend (Timestamped<MessageToUser>) -> Unit,
        val markAllAsReadInDB: suspend () -> Unit,
        val markAsRead: suspend (Instant) -> Unit,
    ) {

        @Pipe
        interface Dependencies {

            val dbAccessor: DBAccessor

            val userId: UserId
        }

        companion object {

            fun create(
                dependencies: Dependencies,
                initialMessages: List<Timestamped<MessageToUser>>,
            ): Factory = Factory(
                initialMessages = initialMessages,
                addToDB = { message ->
                    dependencies.dbAccessor.withConnection { connection ->
                        connection.insertMessageToUser(
                            userId = dependencies.userId,
                            message = message,
                        )
                    }
                },
                markAllAsReadInDB = {
                    dependencies.dbAccessor.withConnection { connection ->
                        connection.markAllMessagesToUserAsRead(
                            userId = dependencies.userId,
                        )
                    }
                },
                markAsRead = TODO(),
            )

            suspend fun readInitialMessagesAndCreate(
                dependencies: Dependencies,
            ): Factory {
                val initialMessages = dependencies
                    .dbAccessor
                    .withConnection { connection ->
                        connection.readUnreadMessagesToUser(
                            userId = dependencies.userId,
                        )
                    }
                return create(
                    dependencies = dependencies,
                    initialMessages = initialMessages,
                )
            }
        }
    }
}
