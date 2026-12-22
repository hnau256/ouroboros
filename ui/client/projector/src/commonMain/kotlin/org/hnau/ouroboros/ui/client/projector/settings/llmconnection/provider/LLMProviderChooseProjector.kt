package org.hnau.ouroboros.ui.client.projector.settings.llmconnection.provider

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Key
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
import org.hnau.ouroboros.ui.client.projector.Localization

class LLMProviderChooseProjector(
    private val model: LLMProviderChooseModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val localization: Localization
    }

    @Composable
    fun Content(
        contentPadding: PaddingValues,
    ) {
        val localization = dependencies.localization
        SScreen(
            contentPadding = contentPadding,
            title = { SText(localization.chooseProvider) },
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
                        importanceToActivate = null,
                    ) {
                        SItem(
                            startAccessory = {
                                SIcon(
                                    Drawable.Vector(
                                        type.fold(
                                            ifDeepSeek = { Icons.Default.Key },
                                            ifOllama = { Icons.Default.Cloud },
                                        )
                                    )
                                )
                            },
                            endAccessory = {
                                SIcon(
                                    Drawable.Vector(Icons.Default.ChevronRight)
                                )
                            },
                        ) {
                            SText(
                                text = type.fold(
                                    ifDeepSeek = { localization.deepSeek },
                                    ifOllama = { localization.ollama },
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
