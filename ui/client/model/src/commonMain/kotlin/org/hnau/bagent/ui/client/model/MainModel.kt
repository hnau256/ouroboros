package org.hnau.bagent.ui.client.model

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import org.hnau.bagent.ui.client.model.settings.SettingsMainModel
import org.hnau.bagent.ui.common.LoggedState
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.app.model.messages.SharedMessagesHolder
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.remotestate.common.CallError

class MainModel(
    scope: CoroutineScope,
    skeleton: Skeleton,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val state: LoggedState

        val settingsOpener: SettingsMainModel.Opener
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

    fun openSettings() {
        dependencies
            .settingsOpener
            .openSettings()
    }

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}
