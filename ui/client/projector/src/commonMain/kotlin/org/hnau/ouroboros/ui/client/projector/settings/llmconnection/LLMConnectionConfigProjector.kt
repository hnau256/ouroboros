package org.hnau.ouroboros.ui.client.projector.settings.llmconnection

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.dto.llm.fold
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.LLMConnectionModel
import org.hnau.ouroboros.ui.client.projector.Localization

class LLMConnectionConfigProjector(
    scope: CoroutineScope,
    model: LLMConnectionModel,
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
        fun Content() {
            model
                .llmConnectionConfig
                .collectAsState()
                .value
                .foldNullable(
                    ifNull = {
                        SText(
                            text = dependencies
                                .localization
                                .notConfigured,
                        )
                    },
                    ifNotNull = { config ->
                        val title = config
                            .key
                            .fold(
                                ifDeepSeek = { "DeepSeek" },
                                ifOllama = { url ->
                                    val urlSuffix = url
                                        ?.let { url -> "($url)" }
                                        .orEmpty()
                                    "Ollama$urlSuffix"
                                },
                            )
                        SText(
                            text = listOfNotNull(
                                title,
                                config.value,
                            ).joinToString(
                                separator = ":",
                            )
                        )
                    }
                )
        }
    }

    @Pipe
    interface Dependencies {

        val localization: Localization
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
