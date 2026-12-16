package org.hnau.bagent.ui.client.model

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.bagent.ui.common.LoggedState
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.app.model.messages.SharedMessagesHolder
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.actionOrInProgressIfExecuting
import org.hnau.remotestate.client.invokeCatching
import org.hnau.remotestate.common.CallError

class SettingsModel(
    scope: CoroutineScope,
    dependencies: Dependencies,
    skeleton: Skeleton,
) {

    data class Opener(
        val openSettings: () -> Unit,
    )

    @Pipe
    interface Dependencies {

        val loggedState: LoggedState
    }

    @Serializable
    /*data*/ class Skeleton

    @Fold
    sealed interface Message {

        data class CallFailed(
            val error: CallError,
        ) : Message
    }

    private val messagesHolder: SharedMessagesHolder<Message> = SharedMessagesHolder()

    val messages: Flow<Message>
        get() = messagesHolder.messages

    val logout: StateFlow<ActionOrElse<Unit, CancelOrInProgress.InProgress>> =
        actionOrInProgressIfExecuting(scope) {
            dependencies
                .loggedState
                .logout
                .invokeCatching()
                .onLeft { error -> messagesHolder.sendMessage(Message.CallFailed(error)) }
        }

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}