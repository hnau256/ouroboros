package org.hnau.bagent.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.hnau.bagent.ui.client.model.RootModel
import org.hnau.bagent.ui.client.model.fold
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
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

    private sealed interface State {

        data object Connecting : State

        data class Disconnected(
            val nextAttemptAt: Instant,
        ) : State

        data class Connected(
            val projector: ConnectedProjector,
        ) : State
    }

    private val state: StateFlow<State> = model
        .state
        .mapWithScope(scope) { scope, state ->
            state.fold(
                ifConnecting = { State.Connecting },
                ifDisconnected = { nextAttemptAt -> State.Disconnected(nextAttemptAt) },
                ifConnected = { connected ->
                    State.Connected(
                        projector = ConnectedProjector(
                            scope = scope,
                            model = connected,
                            dependencies = dependencies.connected(),
                        ),
                    )
                },
            )
        }

    @Composable
    fun Content(
        contentPadding: PaddingValues,
    ) {
        when (val state = state.collectAsState().value) {
            State.Connecting -> MessageScreen(
                contentPadding = contentPadding,
                title = dependencies.localization.appName,
                lines = listOf(dependencies.localization.connecting),
            )

            is State.Disconnected -> MessageScreen(
                contentPadding = contentPadding,
                title = dependencies.localization.appName,
                lines = listOf(
                    dependencies.localization.disconnected,
                    "${dependencies.localization.nextAttemptAt} ${state.nextAttemptAt.formatTime()}",
                ),
            )

            is State.Connected -> state.projector.Content(
                contentPadding = contentPadding,
            )
        }
    }

    private fun Instant.formatTime(): String = toLocalDateTime(TimeZone.currentSystemDefault())
        .time
        .let { time ->
            listOf(time.hour, time.minute, time.second).joinToString(":") { it.toString().padStart(2, '0') }
        }
}
