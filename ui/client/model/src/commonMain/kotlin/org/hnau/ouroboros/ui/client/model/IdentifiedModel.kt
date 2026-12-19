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
            Variant(
                type = LogoutedModel::class,
                identifier = "logouted",
            ),
            Variant(
                type = LoggedModel::class,
                identifier = "logged",
            ),
        ],
        sealedInterfaceName = "IdentifiedModelStateModel",
        wrappedValuePropertyName = "model",
    )
    interface StateModel {

        val goBackHandler: GoBackHandler

        companion object
    }

    @SealUp(
        variants = [
            Variant(
                type = LogoutedModel.Skeleton::class,
                identifier = "logouted",
            ),
            Variant(
                type = LoggedModel.Skeleton::class,
                identifier = "logged",
            )
        ],
        sealedInterfaceName = "IdentifiedModelStateSkeleton",
        wrappedValuePropertyName = "skeleton",
        serializable = true,
    )
    interface StateSkeleton {

        companion object
    }

    val state: StateFlow<IdentifiedModelStateModel> = dependencies
        .state
        .state
        .mapWithScope(scope) { scope, logoutedOrLogged ->
            logoutedOrLogged.fold(
                ifLeft = { logouted ->
                    StateModel.logouted(
                        scope = scope,
                        skeleton = skeleton::state
                            .toAccessor()
                            .shrinkType<_, IdentifiedModelStateSkeleton.Logouted>()
                            .getOrInit { StateSkeleton.logouted() }
                            .skeleton,
                        dependencies = dependencies.logouted(
                            state = logouted,
                        ),
                    )
                },
                ifRight = { logged ->
                    StateModel.logged(
                        scope = scope,
                        skeleton = skeleton::state
                            .toAccessor()
                            .shrinkType<_, IdentifiedModelStateSkeleton.Logged>()
                            .getOrInit { StateSkeleton.logged() }
                            .skeleton,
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
