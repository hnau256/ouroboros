package org.hnau.ouroboros.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import kotlinx.coroutines.CoroutineScope
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.instant
import org.hnau.ouroboros.ui.client.model.MainModel

class MainProjector(
    private val scope: CoroutineScope,
    private val model: MainModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val localization: Localization

        fun mainCircleState(): MainCircleStateProjector.Dependencies

        fun message(): MessageProjector.Dependencies
    }

    private val mainCircleState = MainCircleStateProjector(
        scope = scope,
        dependencies = dependencies.mainCircleState(),
        model = model.mainCircleState,
    )

    private val message = MessageProjector(
        dependencies = dependencies.message(),
        model = model.message,
    )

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
            SLazyTable(
                orientation = Orientation.Vertical,
            ) {
                mainCircleState.content(
                    scope = this,
                )
                message.content(
                    scope = this,
                )
            }
        }
    }
}
