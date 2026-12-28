package org.hnau.ouroboros.ui.server.presenter

import kotlinx.coroutines.CoroutineScope
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.processor.api.UserProcessor
import org.hnau.ouroboros.processor.api.settings.UserSetting
import org.hnau.ouroboros.ui.common.MutableRemoteState
import org.hnau.ouroboros.ui.common.SettingsState
import org.hnau.remotestate.common.toRemoteState

class SettingsPresenter internal constructor(
    scope: CoroutineScope,
    dependencies: Dependencies,
    logout: suspend () -> Unit,
) {

    @Pipe
    interface Dependencies {

        val userProcessor: UserProcessor

        fun llmConnectionConfig(): LLMConnectionConfigPresenter.Dependencies
    }

    internal val state: SettingsState = SettingsState(
        llmConnectionConfig = LLMConnectionConfigPresenter(
            scope = scope,
            dependencies = dependencies.llmConnectionConfig(),
        ).state,
        mainCircleUserPrompt = dependencies
            .userProcessor
            .settings
            .mainCircleUserPrompt
            .toMutableRemoteState(),
        logout = { logout() },
    )

    private fun <T> UserSetting<T>.toMutableRemoteState(): MutableRemoteState<T> = MutableRemoteState(
        current = value.toRemoteState(),
        update = { newValue ->
            update.invoke(newValue)
        },
    )
}
