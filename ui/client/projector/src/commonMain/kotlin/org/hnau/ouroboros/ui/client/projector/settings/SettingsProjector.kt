package org.hnau.ouroboros.ui.client.projector.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.projector.stack.Content
import org.hnau.commons.app.projector.stack.StackProjectorTail
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.ouroboros.ui.client.model.settings.SettingsModel
import org.hnau.ouroboros.ui.client.model.settings.SettingsModelElement
import org.hnau.ouroboros.ui.client.model.settings.fold
import org.hnau.ouroboros.ui.client.projector.settings.llmconnection.LLMConnectionProjector
import org.hnau.ouroboros.ui.client.projector.settings.maincircle.MainCircleUserPromptProjector

class SettingsProjector(
    private val scope: CoroutineScope,
    private val model: SettingsModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings

        fun main(
            strings: SettingsMainProjector.Strings,
        ): SettingsMainProjector.Dependencies

        fun llmConnectionConfig(
            strings: LLMConnectionProjector.Strings,
        ): LLMConnectionProjector.Dependencies

        fun mainCircleUserPrompt(
            strings: MainCircleUserPromptProjector.Strings,
        ): MainCircleUserPromptProjector.Dependencies
    }

    data class Strings(
        val main: SettingsMainProjector.Strings = SettingsMainProjector.Strings(),
        val llmConnectionConfig: LLMConnectionProjector.Strings = LLMConnectionProjector.Strings(),
        val mainCircleUserPrompt: MainCircleUserPromptProjector.Strings = MainCircleUserPromptProjector.Strings(),
    )

    @SealUp(
        variants = [
            Variant(type = SettingsMainProjector::class),
            Variant(type = SettingsProjectorElementPage::class),
        ],
    )
    interface Element {

        @SealUp(
            variants = [
                Variant(type = LLMConnectionProjector::class),
                Variant(type = MainCircleUserPromptProjector::class),
            ],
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

    private val tail: StateFlow<StackProjectorTail<Int, SettingsProjectorElement>> =
        StackProjectorTail(
            scope = scope,
            modelsStack = model.stack,
            extractKey = SettingsModelElement::ordinal,
            createProjector = { scope, model ->
                model.fold(
                    ifSettingsMainModel = { mainModel ->
                        Element.settingsMainProjector(
                            model = mainModel,
                            dependencies = dependencies.main(
                                strings = dependencies.strings.main,
                            ),
                        )
                    },
                    ifSettingsModelElementPage = { pageModel ->
                        Element.settingsProjectorElementPage(
                            pageModel.fold(
                                ifLlmConnectionModel = { lLMConnectionConfigModel ->
                                    Element.Page.llmConnectionProjector(
                                        scope = scope,
                                        model = lLMConnectionConfigModel,
                                        dependencies = dependencies.llmConnectionConfig(
                                            strings = dependencies.strings.llmConnectionConfig,
                                        ),
                                    )
                                },
                                ifMainCircleUserPromptModel = { mainCircleUserPromptModel ->
                                    Element.Page.mainCircleUserPromptProjector(
                                        model = mainCircleUserPromptModel,
                                        dependencies = dependencies.mainCircleUserPrompt(
                                            strings = dependencies.strings.mainCircleUserPrompt,
                                        ),
                                    )
                                },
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