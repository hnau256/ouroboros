package org.hnau.ouroboros.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import org.hnau.commons.app.projector.uikit.bubble.Bubble
import org.hnau.commons.app.projector.uikit.bubble.BubblesShower
import org.hnau.commons.app.projector.uikit.bubble.showBubbles
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.ouroboros.ui.client.model.RemoteModel
import org.hnau.remotestate.client.ConnectionState
import org.hnau.remotestate.client.map
import org.hnau.remotestate.utils.ui.ConnectionStateContent
import org.hnau.remotestate.utils.ui.ConnectionStateLocalization

class RemoteProjector(
    scope: CoroutineScope,
    model: RemoteModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings

        val bubblesShower: BubblesShower

        fun connected(
            strings: ConnectedProjector.Strings,
        ): ConnectedProjector.Dependencies
    }

    data class Strings(
        val connectionError: String = "Не удалось связаться с сервером",
        val connectionState: ConnectionStateLocalization = ConnectionStateLocalization(
            connecting = "Подключение…",
            disconnected = "Нет связи с сервером",
            nextAttemptIn = "Повторная попытка через",
            reconnectNow = "Подключиться сейчас",
        ),
        val connected: ConnectedProjector.Strings = ConnectedProjector.Strings(),
    )

    init {
        dependencies.bubblesShower.showBubbles(
            scope = scope,
            bubbles = model
                .networkErrors
                .map { Bubble(text = dependencies.strings.connectionError) },
        )
    }

    private val state: StateFlow<ConnectionState<ConnectedProjector>> = model
        .state
        .mapWithScope(scope) { scope, state ->
            state.map { connectedModel ->
                ConnectedProjector(
                    scope = scope,
                    model = connectedModel,
                    dependencies = dependencies.connected(
                        strings = dependencies.strings.connected,
                    ),
                )
            }
        }

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        state
            .collectAsState()
            .value
            .ConnectionStateContent(
                contentPadding = contentPadding,
                localization = dependencies.strings.connectionState,
            ) { connected ->
                connected.Content(
                    contentPadding = contentPadding,
                )
            }
    }
}
