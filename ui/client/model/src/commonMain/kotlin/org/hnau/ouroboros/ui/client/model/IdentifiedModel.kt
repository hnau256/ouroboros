package org.hnau.ouroboros.ui.client.model

import arrow.core.Either
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.ouroboros.ui.common.LoggedState
import org.hnau.ouroboros.ui.common.LogoutedState
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.coroutines.flow.state.derivedStateFlowOf
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.getOrInit
import org.hnau.commons.kotlin.shrinkType
import org.hnau.commons.kotlin.toAccessor
import org.hnau.remotestate.common.RemoteState

class IdentifiedModel(
    scope: CoroutineScope,
    private val skeleton: Skeleton,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val state: RemoteState<Either<LogoutedState, LoggedState>>

        fun logouted(
            state: LogoutedState,
        ): LogoutedModel.Dependencies

        fun logged(
            state: LoggedState,
        ): LoggedModel.Dependencies
    }

    @Serializable
    data class Skeleton(
        var state: IdentifiedModelStateSkeleton? = null,
    )

    @SealUp(
        variants = [
            Variant(type = LogoutedModel::class),
            Variant(type = LoggedModel::class),
        ],
    )
    interface State {

        val goBackHandler: GoBackHandler

        companion object
    }

    @SealUp(
        variants = [
            Variant(type = LogoutedModel.Skeleton::class),
            Variant(type = LoggedModel.Skeleton::class),
        ],
        serializable = true,
    )
    interface StateSkeleton {

        companion object
    }

    val state: StateFlow<IdentifiedModelState> = dependencies
        .state
        .state
        .mapWithScope(scope) { scope, logoutedOrLogged ->
            logoutedOrLogged.fold(
                ifLeft = { logouted ->
                    State.logoutedModel(
                        scope = scope,
                        skeleton = skeleton::state
                            .toAccessor()
                            .shrinkType<_, IdentifiedModelStateSkeleton.LogoutedModelSkeleton>()
                            .getOrInit { StateSkeleton.logoutedModelSkeleton() }
                            .stateSkeleton,
                        dependencies = dependencies.logouted(
                            state = logouted,
                        ),
                    )
                },
                ifRight = { logged ->
                    State.loggedModel(
                        scope = scope,
                        skeleton = skeleton::state
                            .toAccessor()
                            .shrinkType<_, IdentifiedModelStateSkeleton.LoggedModelSkeleton>()
                            .getOrInit { StateSkeleton.loggedModelSkeleton() }
                            .stateSkeleton,
                        dependencies = dependencies.logged(
                            state = logged,
                        ),
                    )
                },
            )
        }

    val goBackHandler: GoBackHandler = derivedStateFlowOf(scope) {
        state.state.goBackHandler.state
    }
}
