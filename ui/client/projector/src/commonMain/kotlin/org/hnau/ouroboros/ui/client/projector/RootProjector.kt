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
import org.hnau.ouroboros.ui.client.model.RootModel
import org.hnau.remotestate.client.ConnectionState
import org.hnau.remotestate.client.map
import org.hnau.remotestate.utils.ui.ConnectionStateContent

class RootProjector(
    scope: CoroutineScope,
    model: RootModel,
    private val dependencies: Dependencies,
) {

    @Pipe(fromArguments = true)
    interface Dependencies {

        val localization: Localization

        val bubblesShower: BubblesShower

        fun connected(): ConnectedProjector.Dependencies

        companion object
    }

    init {
        dependencies.bubblesShower.showBubbles(
            scope = scope,
            bubbles = model
                .networkErrors
                .map { Bubble(text = dependencies.localization.connectionError) },
        )
    }

    private val state: StateFlow<ConnectionState<ConnectedProjector>> = model
        .state
        .mapWithScope(scope) { scope, state ->
            state.map { connectedModel ->
                ConnectedProjector(
                    scope = scope,
                    model = connectedModel,
                    dependencies = dependencies.connected(),
                )
            }
        }

    @Composable
    fun Content(
        contentPadding: PaddingValues,
    ) {
        state
            .collectAsState()
            .value
            .ConnectionStateContent(
                contentPadding = contentPadding,
                localization = dependencies.localization.connectionState,
            ) { connected ->
                connected.Content(
                    contentPadding = contentPadding,
                )
            }
    }
}
