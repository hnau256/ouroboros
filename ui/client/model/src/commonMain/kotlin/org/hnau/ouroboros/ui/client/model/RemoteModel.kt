package org.hnau.ouroboros.ui.client.model

import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.messages.SharedMessagesHolder
import org.hnau.commons.app.model.preferences.Preferences
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.derivedStateFlowOf
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.getOrInit
import org.hnau.commons.kotlin.toAccessor
import org.hnau.ouroboros.ui.client.model.server.ServerAddress
import org.hnau.ouroboros.ui.common.RootState
import org.hnau.remotestate.client.ConnectionState
import org.hnau.remotestate.client.connectRemoteState
import org.hnau.remotestate.client.fold
import org.hnau.remotestate.client.map
import org.hnau.remotestate.common.CallError

class RemoteModel(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
    private val skeleton: Skeleton,
) {

    @Pipe
    interface Dependencies {

        val httpClient: HttpClient

        val serverAddress: ServerAddress

        val preferences: Preferences

        fun connected(
            networkErrorShower: NetworkErrorShower,
        ): ConnectedModel.Dependencies
    }

    private val networkErrorsHolder: SharedMessagesHolder<CallError> = SharedMessagesHolder()

    private val networkErrorShower: NetworkErrorShower = NetworkErrorShower(networkErrorsHolder::sendMessage)

    val networkErrors: Flow<CallError>
        get() = networkErrorsHolder.messages

    @Serializable
    data class Skeleton(
        var connected: ConnectedModel.Skeleton? = null,
    )

    val state: StateFlow<ConnectionState<ConnectedModel>> = dependencies
        .httpClient
        .connectRemoteState(
            scope = scope,
            url = dependencies.serverAddress.url + RootState.path,
            serializer = RootState.serializer(),
        )
        .mapWithScope(scope) { scope, connectionState ->
            connectionState.map { rootState ->
                ConnectedModel(
                    scope = scope,
                    root = rootState,
                    dependencies = dependencies.connected(
                        networkErrorShower = networkErrorShower,
                    ),
                    skeleton = skeleton::connected
                        .toAccessor()
                        .getOrInit { ConnectedModel.Skeleton() },
                )
            }
        }

    val goBackHandler: GoBackHandler = derivedStateFlowOf(scope) {
        state.state.fold(
            ifConnecting = { null },
            ifDisconnected = { _, _, _ -> null },
            ifConnected = { it.goBackHandler.state },
        )
    }
}
