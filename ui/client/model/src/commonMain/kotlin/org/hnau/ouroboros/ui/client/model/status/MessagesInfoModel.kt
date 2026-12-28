package org.hnau.ouroboros.ui.client.model.status

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.ouroboros.ui.client.model.messages.MessagesOpener
import org.hnau.ouroboros.ui.common.LoggedState

class MessagesInfoModel(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val messagesOpener: MessagesOpener

        val loggedState: LoggedState
    }

    val unreadMessagesCount: StateFlow<Int> = dependencies
        .loggedState
        .messages
        .unreadMessages
        .state
        .mapState(scope) { it.size }

    fun openMessages() {
        dependencies.messagesOpener.openMessages()
    }
}