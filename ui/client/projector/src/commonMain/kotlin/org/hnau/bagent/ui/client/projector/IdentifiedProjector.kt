package org.hnau.bagent.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.bagent.ui.client.model.IdentifiedModel
import org.hnau.bagent.ui.client.model.fold
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope

class IdentifiedProjector(
    scope: CoroutineScope,
    model: IdentifiedModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        fun logouted(): LogoutedProjector.Dependencies

        fun logged(): LoggedProjector.Dependencies
    }

    private sealed interface State {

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
            is State.Logouted -> state.projector.Content(
                contentPadding = contentPadding,
            )

            is State.Logged -> state.projector.Content(
                contentPadding = contentPadding,
            )
        }
    }
}
