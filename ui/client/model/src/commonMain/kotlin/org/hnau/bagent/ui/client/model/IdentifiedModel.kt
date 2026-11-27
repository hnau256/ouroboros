package org.hnau.bagent.ui.client.model

import arrow.core.Either
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.bagent.ui.common.LoggedState
import org.hnau.bagent.ui.common.LogoutedState
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.getOrInit
import org.hnau.commons.kotlin.toAccessor
import org.hnau.remotestate.common.RemoteState

class IdentifiedModel(
    scope: CoroutineScope,
    state: RemoteState<Either<LogoutedState, LoggedState>>,
    private val skeleton: Skeleton,
) {

    @Serializable
    data class Skeleton(
        var logouted: LogoutedModel.Skeleton? = null,
    )

    @Fold
    sealed interface State {

        data class Logouted(
            val model: LogoutedModel,
        ) : State

        data class Logged(
            val model: LoggedModel,
        ) : State
    }

    val state: StateFlow<State> = state
        .state
        .mapWithScope(scope) { scope, logoutedOrLogged ->
            logoutedOrLogged.fold(
                ifLeft = { logouted ->
                    State.Logouted(
                        model = LogoutedModel(
                            scope = scope,
                            state = logouted,
                            skeleton = skeleton::logouted
                                .toAccessor()
                                .getOrInit { LogoutedModel.Skeleton() },
                        ),
                    )
                },
                ifRight = { logged ->
                    State.Logged(
                        model = LoggedModel(
                            scope = scope,
                            state = logged,
                        ),
                    )
                },
            )
        }
}
