package org.hnau.bagent.ui.server.presenter

import kotlinx.coroutines.CoroutineScope
import org.hnau.bagent.processor.UserProcessor
import org.hnau.bagent.processor.circle.MainCircle
import org.hnau.bagent.ui.common.LoggedState
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.remotestate.common.toRemoteState

class LoggedPresenter(
    scope: CoroutineScope,
    dependencies: Dependencies,
    logout: suspend () -> Unit,
) {

    @Pipe
    interface Dependencies {

        val userProcessor: UserProcessor

        fun settings(): SettingsPresenter.Dependencies
    }

    val state: LoggedState = LoggedState(
        logout = { logout() },
        mainCircleState = dependencies
            .userProcessor
            .mainCircle
            .state
            .mapState(
                scope = scope,
                transform = MainCircle.State::toMainCircleState,
            )
            .toRemoteState(),
        settings = SettingsPresenter(
            dependencies = dependencies.settings(),
        ).state,
    )
}
