package org.hnau.ouroboros.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.ouroboros.ui.client.model.IdentifiedModel
import org.hnau.ouroboros.ui.client.model.fold
import org.hnau.commons.app.projector.uikit.state.StateContent
import org.hnau.commons.app.projector.uikit.transition.TransitionSpec
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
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

    @SealUp(
        variants = [
            Variant(
                type = LogoutedProjector::class,
                identifier = "logouted",
            ),
            Variant(
                type = LoggedProjector::class,
                identifier = "logged",
            ),
        ],
        wrappedValuePropertyName = "projector",
        sealedInterfaceName = "IdentifierStateProjector",
    )
    interface StackElementProjector {

        @Composable
        fun Content(
            contentPadding: PaddingValues,
        )

        companion object
    }

    private val state: StateFlow<IdentifierStateProjector> = model
        .state
        .mapWithScope(scope) { scope, state ->
            state.fold(
                ifLogouted = { logouted ->
                    StackElementProjector.logouted(
                        scope = scope,
                        model = logouted,
                        dependencies = dependencies.logouted(),
                    )
                },
                ifLogged = { logged ->
                    StackElementProjector.logged(
                        scope = scope,
                        model = logged,
                        dependencies = dependencies.logged(),
                    )
                },
            )
        }

    @Composable
    fun Content(
        contentPadding: PaddingValues,
    ) {
        state
            .collectAsState()
            .value
            .StateContent(
                label = "logouted_or_logged",
                transitionSpec = TransitionSpec.rememberCrossfade(),
                contentKey = IdentifierStateProjector::ordinal,
            ) { stateProjector ->
                stateProjector.Content(
                    contentPadding = contentPadding,
                )
            }
    }
}
