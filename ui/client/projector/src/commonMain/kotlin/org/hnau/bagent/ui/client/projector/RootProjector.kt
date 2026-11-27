package org.hnau.bagent.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.hnau.bagent.ui.common.InstallationId
import org.hnau.bagent.ui.common.RootState
import org.hnau.bagent.ui.common.fold
import org.hnau.remotestate.client.RemoteConnectionState
import org.hnau.remotestate.client.fold
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import kotlin.time.Instant

class RootProjector(
    scope: CoroutineScope,
    connection: StateFlow<RemoteConnectionState<RootState>>,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val localization: Localization

        val installationId: InstallationId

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

    private val state: StateFlow<State> = connection
        .flatMapWithScope(scope) { scope, connectionState ->
            connectionState.fold(
                ifConnecting = { MutableStateFlow(State.Connecting) },
                ifConnected = { root -> connected(scope, root) },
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
                    scope.launch {
                        try {
                            identify(dependencies.installationId)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                        }
                    }
                    MutableStateFlow(State.Connecting)
                },
                ifIdentified = { identified ->
                    identified.state.mapState(scope) { logoutedOrLogged ->
                        logoutedOrLogged.fold(
                            ifLeft = { logouted ->
                                State.Logouted(
                                    projector = LogoutedProjector(
                                        state = logouted,
                                        dependencies = dependencies.logouted(),
                                    ),
                                )
                            },
                            ifRight = { logged ->
                                State.Logged(
                                    projector = LoggedProjector(
                                        state = logged,
                                        dependencies = dependencies.logged(),
                                    ),
                                )
                            },
                        )
                    }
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
