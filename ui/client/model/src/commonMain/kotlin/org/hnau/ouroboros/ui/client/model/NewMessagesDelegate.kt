package org.hnau.ouroboros.ui.client.model

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.transform
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.ui.common.MessagesState
import kotlin.time.Instant

class NewMessagesDelegate(
    dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val messagesState: MessagesState
    }

    val messages: Flow<MarkDown> = dependencies
        .messagesState
        .unreadMessages
        .state
        .runningFold<Map<Instant, MarkDown>, State?>(initial = null) { previousState, currentMessages ->
            State(
                previousMessages = currentMessages,
                newMessages = getDelta(
                    previousMessages = previousState?.previousMessages,
                    currentMessages = currentMessages,
                ),
            )
        }
        .filterNotNull()
        .filter { state -> state.newMessages.isNotEmpty() }
        .transform { state ->
            state
                .newMessages
                .forEach { message -> emit(message) }
        }

    private data class State(
        val previousMessages: Map<Instant, MarkDown>,
        val newMessages: List<MarkDown>,
    )

    private companion object {

        fun getDelta(
            previousMessages: Map<Instant, MarkDown>?,
            currentMessages: Map<Instant, MarkDown>,
        ): List<MarkDown> {
            if (previousMessages == null) {
                return emptyList()
            }
            return currentMessages
                .entries
                .filter { entry -> entry.key !in previousMessages.keys }
                .sortedBy { entry -> entry.key }
                .map { entry -> entry.value }
        }
    }
}
