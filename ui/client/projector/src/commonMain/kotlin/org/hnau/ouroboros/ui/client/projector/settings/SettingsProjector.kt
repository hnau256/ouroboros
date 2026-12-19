package org.hnau.ouroboros.ui.client.projector.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.ouroboros.ui.client.model.settings.SettingsModel
import org.hnau.ouroboros.ui.client.model.settings.SettingsModelStackElementModel
import org.hnau.ouroboros.ui.client.model.settings.fold
import org.hnau.ouroboros.ui.client.projector.settings.llmconnection.LLMConnectionConfigProjector
import org.hnau.commons.app.projector.stack.Content
import org.hnau.commons.app.projector.stack.StackProjectorTail
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant

class SettingsProjector(
    private val scope: CoroutineScope,
    private val model: SettingsModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        fun main(): SettingsMainProjector.Dependencies

        fun llmConnectionConfig(): LLMConnectionConfigProjector.Dependencies
    }

    @SealUp(
        variants = [
            Variant(
                type = SettingsMainProjector::class,
                identifier = "main",
            ),
            Variant(
                type = SettingsPageProjector::class,
                identifier = "page",
            ),
        ],
        wrappedValuePropertyName = "projector",
        sealedInterfaceName = "SettingsStackElementProjector",
    )
    interface StackElementProjector {

        @SealUp(
            variants = [
                Variant(
                    type = LLMConnectionConfigProjector::class,
                    identifier = "llmConnectionConfig",
                ),
            ],
            sealedInterfaceName = "SettingsPageProjector",
            wrappedValuePropertyName = "page",
        )
        interface Page {

            @Composable
            fun Content(
                contentPadding: PaddingValues,
            )

            companion object
        }

        @Composable
        fun Content(
            contentPadding: PaddingValues,
        )

        companion object
    }

    private val tail: StateFlow<StackProjectorTail<Int, SettingsStackElementProjector>> =
        StackProjectorTail(
            scope = scope,
            modelsStack = model.stack,
            extractKey = SettingsModelStackElementModel::ordinal,
            createProjector = { scope, model ->
                model.fold(
                    ifMain = { mainModel ->
                        StackElementProjector.main(
                            scope = scope,
                            model = mainModel,
                            dependencies = dependencies.main(),
                        )
                    },
                    ifPage = { pageModel ->
                        StackElementProjector.page(
                            pageModel.fold(
                                ifLlmConnectionConfig = { lLMConnectionConfigModel ->
                                    StackElementProjector.Page.llmConnectionConfig(
                                        scope = scope,
                                        model = lLMConnectionConfigModel,
                                        dependencies = dependencies.llmConnectionConfig(),
                                    )
                                }
                            ),
                        )
                    },
                )
            }
        )

    @Composable
    fun Content(
        contentPadding: PaddingValues,
    ) {
        tail.Content { elementProjector ->
            elementProjector.Content(
                contentPadding = contentPadding,
            )
        }
    }
}