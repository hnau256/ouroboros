package org.hnau.bagent.ui.client.projector.settings.llmconnection

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.map
import org.hnau.bagent.dto.llm.fold
import org.hnau.bagent.ui.client.model.settings.llmconfig.LLMConnectionConfigModel
import org.hnau.bagent.ui.client.model.settings.llmconfig.fold
import org.hnau.bagent.ui.client.projector.Localization
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.context.FContext
import org.hnau.commons.app.projector.fractal.utils.Mood
import org.hnau.commons.app.projector.uikit.bubble.Bubble
import org.hnau.commons.app.projector.uikit.bubble.BubblesShower
import org.hnau.commons.app.projector.uikit.bubble.showBubbles
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.foldNullable

class LLMConnectionConfigProjector(
    scope: CoroutineScope,
    model: LLMConnectionConfigModel,
    private val dependencies: Dependencies,
) {

    class Tab(
        private val model: LLMConnectionConfigModel.Tab,
        private val dependencies: Dependencies,
    ) {

        @Pipe
        interface Dependencies {

            val localization: Localization
        }

        @Composable
        fun Content() {
            model
                .llmConnectionConfig
                .collectAsState()
                .value
                .foldNullable(
                    ifNull = {
                        FContext(
                            update = {
                                this.copy(
                                    mood = Mood.Error,
                                )
                            }
                        ) {
                            SText(
                                text = dependencies
                                    .localization
                                    .notConfigured,
                            )
                        }
                    },
                    ifNotNull = { config ->
                        SText(
                            text = config
                                .fold(
                                    ifDeepSeek = { _, model -> "Deepseek" to model },
                                    ifOllama = { url, model ->
                                        val urlSuffix = url
                                            ?.let { url -> "($url)" }
                                            .orEmpty()
                                        "Ollama$urlSuffix" to model
                                    },
                                )
                                .let { (val title = first, val model = second) ->
                                    listOfNotNull(
                                        title,
                                        model,
                                    ).joinToString(
                                        separator = ":",
                                    )
                                }
                        )

                    }
                )
        }
    }

    @Pipe
    interface Dependencies {

        val localization: Localization

        val bubblesShower: BubblesShower
    }

    init {
        dependencies.bubblesShower.showBubbles(
            scope = scope,
            bubbles = model
                .messages
                .map { message ->
                    message
                        .fold(
                            ifCallFailed = { dependencies.localization.connectionError },
                        )
                        .let(::Bubble)
                },
        )
    }

    @Composable
    fun Content(
        contentPadding: PaddingValues,
    ) {
        SScreen(
            contentPadding = contentPadding,
            title = { SText(dependencies.localization.llmConnectionConfig) },
        ) {

        }
    }
}
