package org.hnau.bagent.ui.client.model

import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.hnau.bagent.ui.common.InstallationId
import org.hnau.bagent.ui.common.RootState
import org.hnau.bagent.ui.common.fold
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.createChild
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.getOrInit
import org.hnau.commons.kotlin.toAccessor
import org.hnau.remotestate.client.connectRemoteState
import org.hnau.remotestate.client.fold
import org.hnau.remotestate.client.invokeCatching
import kotlin.time.Instant

class RootModel(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
    private val skeleton: Skeleton,
) {

    @Pipe
    interface Dependencies {

        val httpClient: HttpClient

        val serverUrl: String

        val installationId: InstallationId

        companion object
    }

    @Serializable
    data class Skeleton(
        var logouted: LogoutedModel.Skeleton? = null,
    )

    @Fold
    sealed interface State {

        data object Connecting : State

        data class Disconnected(
            val nextAttemptAt: Instant,
        ) : State

        data class Logouted(
            val model: LogoutedModel,
        ) : State

        data class Logged(
            val model: LoggedModel,
        ) : State
    }

    val state: StateFlow<State> = dependencies
        .httpClient
        .connectRemoteState(
            scope = scope,
            url = dependencies.serverUrl + RootState.path,
            serializer = RootState.serializer(),
        )
        .flatMapWithScope(scope) { scope, connectionState ->
            connectionState.fold(
                ifConnecting = { MutableStateFlow(State.Connecting) },
                ifConnected = { root, connectionScope ->
                    connected(
                        scope = connectionScope.createChild(
                            additionalContext = scope.coroutineContext.minusKey(Job),
                        ).also { connectedScope ->
                            scope.coroutineContext.job.invokeOnCompletion { connectedScope.cancel() }
                        },
                        root = root,
                    )
                },
                ifDisconnected = { _, nextAttemptAt -> MutableStateFlow(State.Disconnected(nextAttemptAt)) },
            )
        }

    private fun connected(
        scope: CoroutineScope,
        root: RootState,
    ): StateFlow<State> = root
        .phase
        .state
        .flatMapWithScope(scope) { scope, phase ->
            phase.fold(
                ifUnidentified = { identify ->
                    scope.launch { identify.invokeCatching(dependencies.installationId) }
                    MutableStateFlow(State.Connecting)
                },
                ifIdentified = { identified ->
                    identified.state.mapWithScope(scope) { scope, logoutedOrLogged ->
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
                },
            )
        }

    val goBackHandler: GoBackHandler = NeverGoBackHandler
}
