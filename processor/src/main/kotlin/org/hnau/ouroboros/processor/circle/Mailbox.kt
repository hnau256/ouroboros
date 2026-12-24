package org.hnau.ouroboros.processor.circle

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.Timestamped
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.ouroboros.db.ToolId
import org.hnau.ouroboros.db.message.insertMessageToUser
import org.hnau.ouroboros.db.message.markAllMessagesToUserAsRead
import org.hnau.ouroboros.db.message.readMessagesToUser
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.dto.message.MessageToUser
import org.hnau.ouroboros.dto.message.MessageToUserRecord
import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.processor.circle.tool.SendMessageToUserTool
import org.hnau.ouroboros.processor.circle.tool.ToolInfo
import kotlin.time.Clock

class Mailbox internal constructor(
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val factory: Factory

        fun sendMessageTool(
            send: suspend (MessageToUser) -> Unit,
        ): SendMessageToUserTool.Dependencies
    }

    val messages: StateFlow<List<Timestamped<MessageToUserRecord>>> field =
        dependencies.factory.initialMessages.toMutableStateFlowAsInitial()

    suspend fun markAllAsRead() {
        dependencies.factory.markAllAsReadInDB()
        messages.update { currentMessages ->
            currentMessages.map { message ->
                message.copy(
                    value = message.value.copy(isRead = true),
                )
            }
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
            value = MessageToUserRecord(
                message = message,
                isRead = false,
            ),
        )
        dependencies.factory.addToDB(timestampedMessage)
        messages.update { currentMessages -> currentMessages + timestampedMessage }
    }

    data class Factory(
        val initialMessages: List<Timestamped<MessageToUserRecord>>,
        val addToDB: suspend (Timestamped<MessageToUserRecord>) -> Unit,
        val markAllAsReadInDB: suspend () -> Unit,
    ) {

        @Pipe
        interface Dependencies {

            val dbAccessor: DBAccessor

            val userId: UserId
        }

        companion object {

            fun create(
                dependencies: Dependencies,
                initialMessages: List<Timestamped<MessageToUserRecord>>,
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
            )

            suspend fun readInitialMessagesAndCreate(
                dependencies: Dependencies,
            ): Factory {
                val initialMessages = dependencies
                    .dbAccessor
                    .withConnection { connection ->
                        connection.readMessagesToUser(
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
