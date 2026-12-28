package org.hnau.ouroboros.ui.client.projector.settings.llmconnection.provider

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.hnau.commons.app.projector.fractal.SIcon
import org.hnau.commons.app.projector.fractal.SItem
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cells
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.instant
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider.LLMProviderChooseModel
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider.LLMProviderType
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider.fold

class LLMProviderChooseProjector(
    private val model: LLMProviderChooseModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        val chooseProvider: String = "Выберите провайдера",
        val deepSeek: String = "DeepSeek",
        val ollama: String = "Ollama",
    )

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        val strings = dependencies.strings
        SScreen(
            contentPadding = contentPadding,
            title = { SText(strings.chooseProvider) },
        ) {
            SLazyTable(
                orientation = Orientation.Vertical,
            ) {
                cells(
                    items = LLMProviderType.entries,
                    key = { it.ordinal },
                ) { type ->
                    SPanel(
                        modifier = Modifier.fillMaxWidth(),
                        actionOrElseOrDisabled = ActionOrElse.instant { model.onChoose(type) },
                    ) {
                        SItem(
                            endAccessory = {
                                SIcon(
                                    Drawable.Vector(Icons.Default.ChevronRight)
                                )
                            },
                        ) {
                            SText(
                                text = type.fold(
                                    ifDeepSeek = { strings.deepSeek },
                                    ifOllama = { strings.ollama },
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
