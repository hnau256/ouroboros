package org.hnau.bagent.ui.client.model

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.bagent.ui.common.RootState
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.getOrInit
import org.hnau.commons.kotlin.toAccessor

class ConnectedModel(
    scope: CoroutineScope,
    root: RootState,
    skeleton: Skeleton,
) {

    @Serializable
    data class Skeleton(
        var logouted: LogoutedModel.Skeleton? = null,
    )

    val state: StateFlow<Either<LogoutedModel, LoggedModel>> = root
        .state
        .state
        .mapWithScope(scope) { scope, logoutedOrLogged ->
            logoutedOrLogged.fold(
                ifLeft = { logouted ->
                    LogoutedModel(
                        scope = scope,
                        state = logouted,
                        skeleton = skeleton::logouted
                            .toAccessor()
                            .getOrInit { LogoutedModel.Skeleton() },
                    ).left()
                },
                ifRight = { logged ->
                    LoggedModel(
                        scope = scope,
                        state = logged,
                    ).right()
                },
            )
        }
}
