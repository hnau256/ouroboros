package org.hnau.bagent.processor.circle

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.hnau.bagent.db.ToolId
import org.hnau.bagent.db.message.insertMessageToUser
import org.hnau.bagent.db.message.readMessagesToUser
import org.hnau.bagent.db.settings.Settings
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dto.message.MessageToUser
import org.hnau.bagent.dto.user.UserId
import org.hnau.bagent.processor.circle.tool.SendMessageToUserTool
import org.hnau.bagent.processor.circle.tool.ToolInfo
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.Timestamped
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import kotlin.time.Clock
import kotlin.time.Instant

class Mailbox internal constructor(
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val settings: Settings

        val factory: Factory

        val strings: Strings

        fun sendMessageTool(
            send: suspend (MessageToUser) -> Unit,
            strings: SendMessageToUserTool.Strings,
        ): SendMessageToUserTool.Dependencies
    }

    data class Strings(
        val sendMessageTool: SendMessageToUserTool.Strings = SendMessageToUserTool.Strings(),
    )

    val messages: StateFlow<List<Timestamped<MessageToUser>>> field =
        dependencies.factory.initialMessages.toMutableStateFlowAsInitial()

    val lastReadMessageTimestamp: StateFlow<Instant?>
        get() = dependencies.settings.lastReadMessageTimestamp.value

    suspend fun markAllAsRead() {
        val lastMessageTimestamp = messages
            .value
            .maxOfOrNull { message -> message.timestamp }
            ?: return
        dependencies
            .settings
            .lastReadMessageTimestamp
            .update { lastMessageTimestamp to Unit }
    }

    val tools: List<KeyValue<ToolId, ToolInfo<*, *>>> = listOf(
        KeyValue(
            key = SendMessageToUserTool.id,
            value = SendMessageToUserTool.create(
                dependencies = dependencies.sendMessageTool(
                    send = ::send,
                    strings = dependencies.strings.sendMessageTool,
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
