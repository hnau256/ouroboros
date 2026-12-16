package org.hnau.bagent.ui.server.presenter

import org.hnau.bagent.db.settings.Setting
import org.hnau.bagent.processor.UserProcessor
import org.hnau.bagent.ui.common.SettingsState
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.remotestate.common.toRemoteState

class SettingsPresenter(
    dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val userProcessor: UserProcessor
    }

    val state: SettingsState = SettingsState(
        llmConnectionConfig = dependencies
            .userProcessor
            .settings
            .llmConfig
            .toItem(),
    )

    private fun <T> Setting<T>.toItem(): SettingsState.Item<T> = SettingsState.Item(
        current = value.toRemoteState(),
        update = { update { newValue -> newValue to Unit } }
    )
}