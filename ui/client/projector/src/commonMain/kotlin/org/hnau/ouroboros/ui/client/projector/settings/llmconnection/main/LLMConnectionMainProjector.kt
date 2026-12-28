package org.hnau.ouroboros.ui.client.projector.settings.llmconnection.main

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
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.main.LLMConnectionMainModel
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.main.fold

class LLMConnectionMainProjector(
    scope: CoroutineScope,
    model: LLMConnectionMainModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings

        fun empty(
            strings: LLMConnectionEmptyProjector.Strings,
        ): LLMConnectionEmptyProjector.Dependencies

        fun present(
            strings: LLMConnectionPresentProjector.Strings,
        ): LLMConnectionPresentProjector.Dependencies
    }

    data class Strings(
        val empty: LLMConnectionEmptyProjector.Strings = LLMConnectionEmptyProjector.Strings(),
        val present: LLMConnectionPresentProjector.Strings = LLMConnectionPresentProjector.Strings(),
    )

    @SealUp(
        variants = [
            Variant(
                type = LLMConnectionEmptyProjector::class,
                identifier = "empty",
            ),
            Variant(
                type = LLMConnectionPresentProjector::class,
                identifier = "present",
            ),
        ],
        wrappedValuePropertyName = "projector",
    )
    interface Element {

        @Composable
        fun Content(
            contentPadding: PaddingValues,
        )

        companion object
    }

    private val state: StateFlow<LLMConnectionMainProjectorElement> = model
        .state
        .mapWithScope(scope) { _, state ->
            state.fold(
                ifLlmConnectionEmptyModel = { emptyModel ->
                    Element.empty(
                        LLMConnectionEmptyProjector(
                            model = emptyModel,
                            dependencies = dependencies.empty(
                                strings = dependencies.strings.empty,
                            ),
                        ),
                    )
                },
                ifLlmConnectionPresentModel = { presentModel ->
                    Element.present(
                        LLMConnectionPresentProjector(
                            model = presentModel,
                            dependencies = dependencies.present(
                                strings = dependencies.strings.present,
                            ),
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
                label = "LLMConnectionMain",
                contentKey = LLMConnectionMainProjectorElement::ordinal,
                transitionSpec = TransitionSpec.rememberCrossfade(),
            ) { elementProjector ->
                elementProjector.Content(
                    contentPadding = contentPadding,
                )
            }
    }
}
