package org.hnau.bagent.ui.client.model

import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.bagent.ui.common.RootState
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.getOrInit
import org.hnau.commons.kotlin.toAccessor
import org.hnau.remotestate.SessionId
import org.hnau.remotestate.client.RemoteConnectionState
import org.hnau.remotestate.client.connectRemoteState
import kotlin.time.Instant

class RootModel(
    scope: CoroutineScope,
    dependencies: Dependencies,
    skeleton: Skeleton,
) {

    @Pipe
    interface Dependencies {

        val httpClient: HttpClient

        val serverUrl: String

        val sessionId: SessionId

        companion object
    }

    @Serializable
    data class Skeleton(
        var connected: ConnectedModel.Skeleton? = null,
    )

    sealed interface State {

        data object Connecting : State

        data class Connected(
            val model: ConnectedModel,
        ) : State

        data class Disconnected(
            val nextAttemptAt: Instant,
        ) : State
    }

    val state: StateFlow<State> = dependencies
        .httpClient
        .connectRemoteState(
            scope = scope,
            baseUrl = dependencies.serverUrl,
            sessionId = dependencies.sessionId,
            serializer = RootState.serializer(),
        )
        .mapWithScope(scope) { scope, connectionState ->
            when (connectionState) {
                RemoteConnectionState.Connecting -> State.Connecting

                is RemoteConnectionState.Connected -> State.Connected(
                    model = ConnectedModel(
                        scope = scope,
                        root = connectionState.root,
                        skeleton = skeleton::connected
                            .toAccessor()
                            .getOrInit { ConnectedModel.Skeleton() },
                    ),
                )

                is RemoteConnectionState.Disconnected -> State.Disconnected(
                    nextAttemptAt = connectionState.nextAttemptAt,
                )
            }
        }

    val goBackHandler: GoBackHandler = NeverGoBackHandler
}
