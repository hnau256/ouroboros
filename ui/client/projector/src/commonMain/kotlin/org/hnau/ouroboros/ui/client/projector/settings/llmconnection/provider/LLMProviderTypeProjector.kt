package org.hnau.ouroboros.ui.client.projector.settings.llmconnection.provider

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import org.hnau.commons.app.projector.fractal.SButton
import org.hnau.commons.app.projector.fractal.SContentWithActions
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider.LLMProviderTypeModel
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider.fold
import org.hnau.ouroboros.ui.client.projector.settings.llmconnection.provider.type.DeepSeekConfigProjector
import org.hnau.ouroboros.ui.client.projector.settings.llmconnection.provider.type.OllamaConfigProjector

class LLMProviderTypeProjector(
    scope: CoroutineScope,
    private val model: LLMProviderTypeModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings

        fun deepSeek(
            strings: DeepSeekConfigProjector.Strings,
        ): DeepSeekConfigProjector.Dependencies

        fun ollama(
            strings: OllamaConfigProjector.Strings,
        ): OllamaConfigProjector.Dependencies
    }

    data class Strings(
        val llmConnectionConfig: String = "Подключение к LLM",
        val save: String = "Сохранить",
        val deepSeek: DeepSeekConfigProjector.Strings = DeepSeekConfigProjector.Strings(),
        val ollama: OllamaConfigProjector.Strings = OllamaConfigProjector.Strings(),
    )

    @SealUp(
        variants = [
            Variant(
                type = DeepSeekConfigProjector::class,
                identifier = "deepSeek",
            ),
            Variant(
                type = OllamaConfigProjector::class,
                identifier = "ollama",
            ),
        ],
        wrappedValuePropertyName = "projector",
    )
    interface Element {

        @Composable
        fun Content()

        companion object
    }

    private val element: LLMProviderTypeProjectorElement = model
        .type
        .fold(
            ifDeepSeekConfigModel = { deepSeekModel ->
                Element.deepSeek(
                    DeepSeekConfigProjector(
                        scope = scope,
                        model = deepSeekModel,
                        dependencies = dependencies.deepSeek(
                            strings = dependencies.strings.deepSeek,
                        ),
                    ),
                )
            },
            ifOllamaConfigModel = { ollamaModel ->
                Element.ollama(
                    OllamaConfigProjector(
                        scope = scope,
                        model = ollamaModel,
                        dependencies = dependencies.ollama(
                            strings = dependencies.strings.ollama,
                        ),
                    ),
                )
            },
        )

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        SScreen(
            contentPadding = contentPadding,
            title = { SText(dependencies.strings.llmConnectionConfig) },
        ) {
            SContentWithActions(
                content = {
                    SLazyTable(
                        orientation = Orientation.Vertical,
                    ) {
                        cell(key = "config") {
                            element.Content()
                        }
                    }
                },
                actions = {
                    SButton(
                        modifier = Modifier.fillMaxWidth(),
                        actionOrElseOrDisabled = model
                            .saveOrInProgressOrDisabled
                            .collectAsState()
                            .value,
                        titleOrIcon = TitleOrIcon.Both(
                            title = dependencies.strings.save,
                            icon = Drawable.Vector(Icons.Default.Save),
                        ),
                    )
                },
            )
        }
    }
}
