package org.hnau.ouroboros.ui.client.model.messages

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.Timestamped
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.ui.common.LoggedState

class MessagesModel(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val loggedState: LoggedState
    }

    val unreadMessages: StateFlow<List<Timestamped<MarkDown>>> = dependencies
        .loggedState
        .messages
        .unreadMessages
        .state
        .mapState(scope) { messages ->
            messages
                .map { (val timestamp = key, val message = value) ->
                    Timestamped(
                        timestamp = timestamp,
                        value = message,
                    )
                }
                .sortedBy(Timestamped<*>::timestamp)
        }

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}