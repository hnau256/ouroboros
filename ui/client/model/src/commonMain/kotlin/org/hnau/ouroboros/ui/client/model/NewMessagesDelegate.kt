package org.hnau.ouroboros.ui.client.model

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.hnau.commons.app.model.messages.SharedMessagesHolder
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.ui.common.MessagesState
import kotlin.time.Instant

class NewMessagesDelegate(
    scope: CoroutineScope,
    dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val messagesState: MessagesState
    }

    private val messagesHolder: SharedMessagesHolder<MarkDown> = SharedMessagesHolder()

    val messages: Flow<MarkDown>
        get() = messagesHolder.messages

    init {
        val unreadMessages = dependencies.messagesState.unreadMessages.state
        var knownTimestamps: Set<Instant> = unreadMessages.value.keys
        scope.launch {
            unreadMessages.collect { messages ->
                val newMessages = messages
                    .entries
                    .filter { entry -> entry.key !in knownTimestamps }
                    .sortedBy { entry -> entry.key }
                knownTimestamps = messages.keys
                newMessages.forEach { entry ->
                    messagesHolder.sendMessage(entry.value)
                }
            }
        }
    }
}
