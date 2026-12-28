package org.hnau.ouroboros.processor.impl.circle

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.Timestamped
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.api.attention.Attention
import org.hnau.ouroboros.processor.api.circle.Mailbox
import org.hnau.ouroboros.processor.api.message.MessageToUser
import org.hnau.ouroboros.processor.api.utils.toTimestampedMap
import org.hnau.ouroboros.processor.impl.circle.tool.SendMessageToUserTool
import org.hnau.ouroboros.processor.impl.circle.tool.ToolInfo
import org.hnau.ouroboros.processor.impl.storage.UserMessagesStorage
import kotlin.time.Clock
import kotlin.time.Instant

internal class MailboxImpl(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    internal interface Dependencies {

        val messagesStorage: UserMessagesStorage

        fun sendMessageTool(
            send: suspend (MessageToUser) -> Unit,
        ): SendMessageToUserTool.Dependencies
    }

    private val messages: MutableStateFlow<List<Timestamped<MessageToUser>>> =
        dependencies.messagesStorage.initialMessages.toMutableStateFlowAsInitial()

    private val attentions: StateFlow<Map<Instant, Attention.Message>> = messages.mapState(
        scope = scope,
    ) { messagesList ->
        messagesList
            .toTimestampedMap()
            .mapValues { timestampedMessage ->
                (val timestamp = key, val message = value) = timestampedMessage
                Attention.Message(
                    message = Timestamped(timestamp, message),
                    markAsRead = {
                        dependencies.messagesStorage.markAsRead(timestamp)
                        messages.update { messages ->
                            messages.filter { (val itemTimestamp = timestamp) ->
                                itemTimestamp != timestamp
                            }
                        }
                    },
                )
            }
    }

    val api: Mailbox = Mailbox(
        messages = messages,
        attentions = attentions,
        markAllAsRead = {
            dependencies.messagesStorage.markAllAsReadInDB()
            messages.update { emptyList() }
        },
        send = { message ->
            val timestampedMessage = Timestamped(
                timestamp = Clock.System.now(),
                value = message,
            )
            dependencies.messagesStorage.addToDB(timestampedMessage)
            messages.update { currentMessages -> currentMessages + timestampedMessage }
        },
    )

    val tools: List<KeyValue<ToolId, ToolInfo<*, *>>> = listOf(
        KeyValue(
            key = SendMessageToUserTool.id,
            value = SendMessageToUserTool.create(
                dependencies = dependencies.sendMessageTool(
                    send = api.send,
                ),
            ),
        ),
    )
}
