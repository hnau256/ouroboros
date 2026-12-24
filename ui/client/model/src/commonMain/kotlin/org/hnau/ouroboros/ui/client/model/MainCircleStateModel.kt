package org.hnau.ouroboros.ui.client.model

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.actionOrInProgressIfExecuting
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.ouroboros.ui.common.LoggedState
import org.hnau.ouroboros.ui.common.fold
import org.hnau.remotestate.client.invokeCatching
import org.hnau.remotestate.common.RemoteFunction

class MainCircleStateModel(
    scope: CoroutineScope,
    dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val loggedState: LoggedState

        val networkErrorShower: NetworkErrorShower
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