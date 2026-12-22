package org.hnau.ouroboros.ui.client.projector.settings.llmconnection.main

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Key
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.hnau.commons.app.projector.fractal.SIcon
import org.hnau.commons.app.projector.fractal.SItem
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.instant
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.main.LLMConnectionEmptyModel
import org.hnau.ouroboros.ui.client.projector.Localization

class LLMConnectionEmptyProjector(
    private val model: LLMConnectionEmptyModel,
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
            title = { SText(localization.llmConnectionConfig) },
        ) {
            SLazyTable(
                orientation = Orientation.Vertical,
            ) {
                cell(key = "empty") {
                    SPanel(
                        modifier = Modifier.fillMaxWidth(),
                        actionOrElseOrDisabled = ActionOrElse.instant(model.openProviderConfig),
                        importanceToActivate = null,
                    ) {
                        SItem(
                            startAccessory = {
                                SIcon(Drawable.Vector(Icons.Default.Key))
                            },
                            topAccessory = {
                                SText(localization.notConfigured)
                            },
                            endAccessory = {
                                SIcon(Drawable.Vector(Icons.Default.ChevronRight))
                            },
                        ) {
                            SText(localization.configureProvider)
                        }
                    }
                }
            }
        }
    }
}
