package org.hnau.ouroboros.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.map
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.uikit.bubble.Bubble
import org.hnau.commons.app.projector.uikit.bubble.BubblesShower
import org.hnau.commons.app.projector.uikit.bubble.showBubbles
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.instant
import org.hnau.ouroboros.ui.client.model.MainModel
import org.hnau.ouroboros.ui.client.model.fold

class MainProjector(
    scope: CoroutineScope,
    private val model: MainModel,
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
            title = { SText(dependencies.localization.appName) },
            actions = {
                Action(
                    actionOrElseOrDisabled = ActionOrElse.instant { model.openSettings() },
                    titleOrIcon = TitleOrIcon.Icon(
                        Drawable.Painter(
                            rememberVectorPainter(Icons.Default.Settings),
                        )
                    )
                )
            }
        ) {

        }
    }
}
