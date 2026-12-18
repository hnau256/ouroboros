package org.hnau.bagent.ui.client.projector.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.map
import org.hnau.bagent.ui.client.model.settings.SettingsMainModel
import org.hnau.bagent.ui.client.model.settings.fold
import org.hnau.bagent.ui.client.projector.Localization
import org.hnau.commons.app.projector.fractal.SButton
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.uikit.bubble.Bubble
import org.hnau.commons.app.projector.uikit.bubble.BubblesShower
import org.hnau.commons.app.projector.uikit.bubble.showBubbles
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.gen.pipe.annotations.Pipe

class SettingsMainProjector(
    scope: CoroutineScope,
    private val model: SettingsMainModel,
    private val dependencies: Dependencies,
) {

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
            title = { SText(dependencies.localization.settings) },
        ) {
            SLazyTable(
                orientation = Orientation.Vertical,
            ) {
                cell(key = "logout") {
                    SButton(
                        modifier = Modifier.fillMaxWidth(),
                        actionOrElseOrDisabled = model.logout.collectAsState().value,
                        titleOrIcon = TitleOrIcon.Both(
                            title = dependencies.localization.logout,
                            icon = Drawable.Painter(
                                rememberVectorPainter(
                                    Icons.AutoMirrored.Filled.Logout,
                                )
                            )
                        ),
                    )
                }
            }
        }
    }
}
