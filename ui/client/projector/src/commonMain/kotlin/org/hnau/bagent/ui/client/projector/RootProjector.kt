package org.hnau.bagent.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.hnau.bagent.ui.client.model.RootModel
import org.hnau.commons.app.projector.uikit.state.StateContent
import org.hnau.commons.app.projector.uikit.transition.TransitionSpec
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.remotestate.client.ConnectionState
import org.hnau.remotestate.client.fold
import org.hnau.remotestate.client.map
import org.hnau.remotestate.client.ordinal
import kotlin.time.Instant

class RootProjector(
    scope: CoroutineScope,
    model: RootModel,
    private val dependencies: Dependencies,
) {

    @Pipe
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
        state.Content(
            contentPadding = contentPadding,
        ) { connected ->
            connected.Content(
                contentPadding = contentPadding,
            )
        }
    }

    @Composable
    private fun <T> StateFlow<ConnectionState<T>>.Content(
        modifier: Modifier = Modifier,
        contentPadding: PaddingValues,
        content: @Composable (T) -> Unit,
    ) {
        this
            .collectAsState()
            .value
            .StateContent(
                modifier = modifier,
                label = "ConnectionState",
                contentKey = ConnectionState<T>::ordinal,
                transitionSpec = TransitionSpec.rememberCrossfade(),
            ) { state ->
                state.fold(
                    ifConnecting = {
                        MessageScreen(
                            contentPadding = contentPadding,
                            title = dependencies.localization.appName,
                            lines = listOf(dependencies.localization.connecting),
                        )
                    },
                    ifDisconnected = { cause, nextAttemptAt ->
                        MessageScreen(
                            contentPadding = contentPadding,
                            title = dependencies.localization.appName,
                            lines = listOf(
                                dependencies.localization.disconnected,
                                "${dependencies.localization.nextAttemptAt} ${nextAttemptAt.formatTime()}",
                            ),
                        )
                    },
                    ifConnected = { connected ->
                        content(connected)
                    },
                )
            }
    }

    private fun Instant.formatTime(): String = toLocalDateTime(TimeZone.currentSystemDefault())
        .time
        .let { time ->
            listOf(time.hour, time.minute, time.second).joinToString(":") {
                it.toString().padStart(2, '0')
            }
        }
}
