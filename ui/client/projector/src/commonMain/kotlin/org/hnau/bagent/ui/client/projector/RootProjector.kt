package org.hnau.bagent.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.hnau.bagent.ui.client.model.RootModel
import org.hnau.bagent.ui.client.model.fold
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.utils.Orientation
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

        fun logouted(): LogoutedProjector.Dependencies

        fun logged(): LoggedProjector.Dependencies

        companion object
    }

    private sealed interface State {

        data object Connecting : State

        data class Disconnected(
            val nextAttemptAt: Instant,
        ) : State

        data class Logouted(
            val projector: LogoutedProjector,
        ) : State

        data class Logged(
            val projector: LoggedProjector,
        ) : State
    }

    private val state: StateFlow<State> = model
        .state
        .mapWithScope(scope) { scope, state ->
            state.fold(
                ifConnecting = { State.Connecting },
                ifDisconnected = { nextAttemptAt -> State.Disconnected(nextAttemptAt) },
                ifLogouted = { logouted ->
                    State.Logouted(
                        projector = LogoutedProjector(
                            scope = scope,
                            model = logouted,
                            dependencies = dependencies.logouted(),
                        ),
                    )
                },
                ifLogged = { logged ->
                    State.Logged(
                        projector = LoggedProjector(
                            scope = scope,
                            model = logged,
                            dependencies = dependencies.logged(),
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
            State.Connecting -> Message(
                contentPadding = contentPadding,
                lines = listOf(dependencies.localization.connecting),
            )

            is State.Logouted -> state.projector.Content(
                contentPadding = contentPadding,
            )

            is State.Logged -> state.projector.Content(
                contentPadding = contentPadding,
            )

            is State.Disconnected -> Message(
                contentPadding = contentPadding,
                lines = listOf(
                    dependencies.localization.disconnected,
                    "${dependencies.localization.nextAttemptAt} ${state.nextAttemptAt.formatTime()}",
                ),
            )
        }
    }

    @Composable
    private fun Message(
        contentPadding: PaddingValues,
        lines: List<String>,
    ) {
        SScreen(
            contentPadding = contentPadding,
            title = { SText(dependencies.localization.appName) },
        ) {
            SLazyTable(
                orientation = Orientation.Vertical,
            ) {
                cell {
                    SPanel(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        lines.forEach { line -> SText(line) }
                    }
                }
            }
        }
    }

    private fun Instant.formatTime(): String = toLocalDateTime(TimeZone.currentSystemDefault())
        .time
        .let { time ->
            listOf(time.hour, time.minute, time.second).joinToString(":") { it.toString().padStart(2, '0') }
        }
}
