package org.hnau.ouroboros.ui.client.projector.settings.llmconnection.provider

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.projector.stack.Content
import org.hnau.commons.app.projector.stack.StackProjectorTail
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider.LLMProviderModel
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider.LLMProviderModelElement
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider.fold

class LLMProviderProjector(
    scope: CoroutineScope,
    private val model: LLMProviderModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        fun choose(): LLMProviderChooseProjector.Dependencies

        fun type(): LLMProviderTypeProjector.Dependencies
    }

    @SealUp(
        variants = [
            Variant(
                type = LLMProviderChooseProjector::class,
                identifier = "choose",
            ),
            Variant(
                type = LLMProviderTypeProjector::class,
                identifier = "type",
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

    private val tail: StateFlow<StackProjectorTail<Int, LLMProviderProjectorElement>> =
        StackProjectorTail(
            scope = scope,
            modelsStack = model.stack,
            extractKey = LLMProviderModelElement::ordinal,
            createProjector = { scope, model ->
                model.fold(
                    ifLlmProviderChooseModel = { chooseModel ->
                        Element.choose(
                            LLMProviderChooseProjector(
                                model = chooseModel,
                                dependencies = dependencies.choose(),
                            ),
                        )
                    },
                    ifLlmProviderTypeModel = { typeModel ->
                        Element.type(
                            LLMProviderTypeProjector(
                                scope = scope,
                                model = typeModel,
                                dependencies = dependencies.type(),
                            ),
                        )
                    },
                )
            }
        )

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        tail.Content { elementProjector ->
            elementProjector.Content(
                contentPadding = contentPadding,
            )
        }
    }
}
