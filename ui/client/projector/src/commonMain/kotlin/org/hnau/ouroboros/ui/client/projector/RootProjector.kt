package org.hnau.ouroboros.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.ouroboros.ui.client.model.RootModel
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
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

        fun connected(): ConnectedProjector.Dependencies

        companion object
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
