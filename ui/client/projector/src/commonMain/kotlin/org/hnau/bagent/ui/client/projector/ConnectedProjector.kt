package org.hnau.bagent.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import arrow.core.Either
import arrow.core.left
import arrow.core.right
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.bagent.ui.client.model.ConnectedModel
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope

class ConnectedProjector(
    scope: CoroutineScope,
    model: ConnectedModel,
    dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        fun logouted(): LogoutedProjector.Dependencies

        fun logged(): LoggedProjector.Dependencies
    }

    private val state: StateFlow<Either<LogoutedProjector, LoggedProjector>> = model
        .state
        .mapWithScope(scope) { scope, logoutedOrLogged ->
            logoutedOrLogged.fold(
                ifLeft = { logouted ->
                    LogoutedProjector(
                        scope = scope,
                        model = logouted,
                        dependencies = dependencies.logouted(),
                    ).left()
                },
                ifRight = { logged ->
                    LoggedProjector(
                        model = logged,
                        dependencies = dependencies.logged(),
                    ).right()
                },
            )
        }

    @Composable
    fun Content(
        contentPadding: PaddingValues,
    ) {
        state.collectAsState().value.fold(
            ifLeft = { logouted -> logouted.Content(contentPadding) },
            ifRight = { logged -> logged.Content(contentPadding) },
        )
    }
}
