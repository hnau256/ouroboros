package org.hnau.ouroboros.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.projector.uikit.state.StateContent
import org.hnau.commons.app.projector.uikit.transition.TransitionSpec
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.ouroboros.ui.client.model.IdentifiedModel
import org.hnau.ouroboros.ui.client.model.fold

class IdentifiedProjector(
    scope: CoroutineScope,
    model: IdentifiedModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings

        fun logouted(
            strings: LogoutedProjector.Strings,
        ): LogoutedProjector.Dependencies

        fun logged(
            strings: LoggedProjector.Strings,
        ): LoggedProjector.Dependencies
    }

    data class Strings(
        val logouted: LogoutedProjector.Strings = LogoutedProjector.Strings(),
        val logged: LoggedProjector.Strings = LoggedProjector.Strings(),
    )

    @SealUp(
        variants = [
            Variant(type = LogoutedProjector::class),
            Variant(type = LoggedProjector::class),
        ],
    )
    interface Element {

        @Composable
        fun Content(
            contentPadding: PaddingValues,
        )

        companion object
    }

    private val state: StateFlow<IdentifiedProjectorElement> = model
        .state
        .mapWithScope(scope) { scope, state ->
            state.fold(
                ifLogoutedModel = { logouted ->
                    Element.logoutedProjector(
                        scope = scope,
                        model = logouted,
                        dependencies = dependencies.logouted(
                            strings = dependencies.strings.logouted,
                        ),
                    )
                },
                ifLoggedModel = { logged ->
                    Element.loggedProjector(
                        scope = scope,
                        model = logged,
                        dependencies = dependencies.logged(
                            strings = dependencies.strings.logged,
                        ),
                    )
                },
            )
        }

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        state
            .collectAsState()
            .value
            .StateContent(
                label = "logouted_or_logged",
                transitionSpec = TransitionSpec.rememberCrossfade(),
                contentKey = IdentifiedProjectorElement::ordinal,
            ) { stateProjector ->
                stateProjector.Content(
                    contentPadding = contentPadding,
                )
            }
    }
}
