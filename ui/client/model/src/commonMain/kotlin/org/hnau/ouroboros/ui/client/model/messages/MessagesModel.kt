package org.hnau.ouroboros.ui.client.model.messages

import arrow.core.NonEmptyList
import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.Timestamped
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.actionOrCancelIfExecuting
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.stickNotNull
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.ui.client.model.NetworkErrorShower
import org.hnau.ouroboros.ui.client.model.invokeCatching
import org.hnau.ouroboros.ui.common.MessagesState

class MessagesModel(
    private val scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val messagesState: MessagesState

        val networkErrorShower: NetworkErrorShower
    }

    val unreadMessages: StateFlow<StateFlow<NonEmptyList<Timestamped<MarkDown>>>?> =
        dependencies
            .messagesState
            .unreadMessages
            .state
            .mapState(
                scope = scope,
            ) { messages ->
                messages
                    .map { (val timestamp = key, val message = value) ->
                        Timestamped(
                            timestamp = timestamp,
                            value = message,
                        )
                    }
                    .sortedBy(Timestamped<*>::timestamp)
                    .toNonEmptyListOrNull()
            }
            .stickNotNull(
                scope = scope,
            )

    val markAllAsRead: StateFlow<ActionOrElse<Unit, CancelOrInProgress.Cancel>> =
        actionOrCancelIfExecuting(scope) {
            dependencies
                .messagesState
                .markAllAsRead
                .invokeCatching(dependencies.networkErrorShower)
        }

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}