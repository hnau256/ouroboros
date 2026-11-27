package org.hnau.bagent.ui.client.model

import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.job
import kotlinx.serialization.Serializable
import org.hnau.bagent.ui.common.RootState
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.createChild
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.getOrInit
import org.hnau.commons.kotlin.toAccessor
import org.hnau.remotestate.client.connectRemoteState
import org.hnau.remotestate.client.fold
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

        fun connected(): ConnectedModel.Dependencies

        companion object
    }

    @Serializable
    data class Skeleton(
        var connected: ConnectedModel.Skeleton? = null,
    )

    @Fold
    sealed interface State {

        data object Connecting : State

        data class Disconnected(
            val nextAttemptAt: Instant,
        ) : State

        data class Connected(
            val model: ConnectedModel,
        ) : State
    }

    val state: StateFlow<State> = dependencies
        .httpClient
        .connectRemoteState(
            scope = scope,
            url = dependencies.serverUrl + RootState.path,
            serializer = RootState.serializer(),
        )
        .mapWithScope(scope) { scope, connectionState ->
            connectionState.fold(
                ifConnecting = { State.Connecting },
                ifConnected = { root, connectionScope ->
                    State.Connected(
                        model = ConnectedModel(
                            scope = connectionScope.createChild(
                                additionalContext = scope.coroutineContext.minusKey(Job),
                            ).also { connectedScope ->
                                scope.coroutineContext.job.invokeOnCompletion { connectedScope.cancel() }
                            },
                            root = root,
                            dependencies = dependencies.connected(),
                            skeleton = skeleton::connected
                                .toAccessor()
                                .getOrInit { ConnectedModel.Skeleton() },
                        ),
                    )
                },
                ifDisconnected = { _, nextAttemptAt -> State.Disconnected(nextAttemptAt) },
            )
        }

    val goBackHandler: GoBackHandler = NeverGoBackHandler
}
