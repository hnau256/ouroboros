package org.hnau.ouroboros.ui.client.model.main

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.actionOrInProgressIfExecuting
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.coroutines.instant
import org.hnau.ouroboros.ui.client.model.NetworkErrorShower
import org.hnau.ouroboros.ui.client.model.settings.SettingsOpener
import org.hnau.ouroboros.ui.client.model.settings.SettingsTab
import org.hnau.ouroboros.ui.common.LoggedState
import org.hnau.ouroboros.ui.common.fold
import org.hnau.remotestate.client.invokeCatching

class MainCircleStateModel(
    scope: CoroutineScope,
    dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val loggedState: LoggedState

        val networkErrorShower: NetworkErrorShower

        val settingsOpener: SettingsOpener
    }

    @Fold(
        ordinal = true,
    )
    sealed interface State {

        data object WaitingForLLMConfig : State

        data object WaitingForNewMemoryRecords : State

        data object Working : State

        data class IterationError(
            val error: String,
            val tryAgain: StateFlow<ActionOrElse<Unit, CancelOrInProgress.InProgress>>,
        ) : State
    }

    val openLLMConfig: StateFlow<ActionOrElse<Unit, CancelOrInProgress.InProgress>> =
        MutableStateFlow<ActionOrElse<Unit, CancelOrInProgress.InProgress>>(
            ActionOrElse.instant {
                dependencies
                    .settingsOpener
                    .openSettings(SettingsTab.LLMConfig)
            }
        )

    val state: StateFlow<State> = dependencies
        .loggedState
        .mainCircleState
        .state
        .mapWithScope(scope) { scope, state ->
            state.fold(
                ifIterationError = { error, tryAgain ->
                    State.IterationError(
                        error = error,
                        tryAgain = actionOrInProgressIfExecuting(scope) {
                            tryAgain
                                .invokeCatching()
                                .onLeft(dependencies.networkErrorShower::show)
                        }
                    )
                },
                ifWorking = { State.Working },
                ifWaitingForLLMConfig = { State.WaitingForLLMConfig },
                ifWaitingForNewMemoryRecords = { State.WaitingForNewMemoryRecords },
            )
        }
}