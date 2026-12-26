package org.hnau.ouroboros.ui.client.projector.settings.llmconnection

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.stack.Content
import org.hnau.commons.app.projector.stack.StackProjectorTail
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.dto.llm.fold
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.LLMConnectionModel
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.LLMConnectionModelElement
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.fold
import org.hnau.ouroboros.ui.client.projector.Localization
import org.hnau.ouroboros.ui.client.projector.settings.llmconnection.main.LLMConnectionMainProjector
import org.hnau.ouroboros.ui.client.projector.settings.llmconnection.provider.LLMProviderProjector

class LLMConnectionProjector(
    private val scope: CoroutineScope,
    private val model: LLMConnectionModel,
    private val dependencies: Dependencies,
) {

    class Tab(
        private val model: LLMConnectionModel.Tab,
        private val dependencies: Dependencies,
    ) {

        @Pipe
        interface Dependencies {

            val localization: Localization
        }

        val isSuccess: StateFlow<Boolean>
            get() = model.isSuccess

        @Composable
        internal fun Content() {
            model
                .llmConnectionConfig
                .collectAsState()
                .value
                .foldNullable(
                    ifNull = {
                        SText(
                            text = dependencies.localization.notConfigured,
                        )
                    },
                    ifNotNull = { config ->
                        val title = config
                            .key
                            .fold(
                                ifDeepSeek = { dependencies.localization.deepSeek },
                                ifOllama = { dependencies.localization.ollama },
                            )
                        val modelTitle = config
                            .value
                            ?.id
                            ?.let { modelId -> ":$modelId" }
                            .orEmpty()
                        SText(
                            text = title + modelTitle,
                        )
                    }
                )
        }
    }

    @Pipe
    interface Dependencies {

        fun llmProvider(): LLMProviderProjector.Dependencies

        fun llmConnectionMainConfig(): LLMConnectionMainProjector.Dependencies
    }

    @SealUp(
        variants = [
            Variant(
                type = LLMProviderProjector::class,
                identifier = "llmProvider",
            ),
            Variant(
                type = LLMConnectionMainProjector::class,
                identifier = "llmConnectionMain",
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

    private val tail: StateFlow<StackProjectorTail<Int, LLMConnectionProjectorElement>> =
        StackProjectorTail(
            scope = scope,
            modelsStack = model.stack,
            extractKey = LLMConnectionModelElement::ordinal,
            createProjector = { scope, model ->
                model.fold(
                    ifLlmProviderModel = { providerModel ->
                        Element.llmProvider(
                            LLMProviderProjector(
                                scope = scope,
                                model = providerModel,
                                dependencies = dependencies.llmProvider(),
                            ),
                        )
                    },
                    ifLlmConnectionMainModel = { mainModel ->
                        Element.llmConnectionMain(
                            LLMConnectionMainProjector(
                                scope = scope,
                                model = mainModel,
                                dependencies = dependencies.llmConnectionMainConfig(),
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
