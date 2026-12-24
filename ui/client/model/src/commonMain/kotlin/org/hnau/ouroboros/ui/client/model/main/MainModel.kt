package org.hnau.ouroboros.ui.client.model.main

import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.ui.client.model.messages.MessagesOpener
import org.hnau.ouroboros.ui.client.model.settings.SettingsModel
import org.hnau.ouroboros.ui.common.LoggedState

class MainModel(
    scope: CoroutineScope,
    skeleton: Skeleton,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val settingsOpener: SettingsModel.Opener

        val loggedState: LoggedState

        fun mainCircleState(): MainCircleStateModel.Dependencies

        fun messagesInfo(): MessagesInfoModel.Dependencies

        fun message(): MessageModel.Dependencies
    }

    @Serializable
    data class Skeleton(
        val message: MessageModel.Skeleton = MessageModel.Skeleton(),
    )

    val mainCircleState = MainCircleStateModel(
        scope = scope,
        dependencies = dependencies.mainCircleState(),
    )

    val messagesInfo = MessagesInfoModel(
        scope = scope,
        dependencies = dependencies.messagesInfo(),
    )

    val message = MessageModel(
        scope = scope,
        dependencies = dependencies.message(),
        skeleton = skeleton.message,
    )

    fun openSettings() {
        dependencies
            .settingsOpener
            .openSettings()
    }

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}
