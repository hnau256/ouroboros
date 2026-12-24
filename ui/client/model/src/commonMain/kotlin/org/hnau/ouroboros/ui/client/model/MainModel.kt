package org.hnau.ouroboros.ui.client.model

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.ui.client.model.settings.SettingsModel
import org.hnau.ouroboros.ui.common.LoggedState
import org.hnau.ouroboros.ui.common.MainCircleState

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
