package org.hnau.ouroboros.ui.client.projector.main

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import kotlinx.coroutines.CoroutineScope
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.separator
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.instant
import org.hnau.ouroboros.ui.client.model.main.MainModel
import org.hnau.ouroboros.ui.client.projector.Localization

class MainProjector(
    private val scope: CoroutineScope,
    private val model: MainModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val localization: Localization

        fun mainCircleState(): MainCircleStateProjector.Dependencies

        fun messagesInfo(): MessagesInfoProjector.Dependencies

        fun memoryInfo(): MemoryInfoProjector.Dependencies

        fun message(): MessageProjector.Dependencies
    }

    private val mainCircleState = MainCircleStateProjector(
        scope = scope,
        dependencies = dependencies.mainCircleState(),
        model = model.mainCircleState,
    )

    private val messagesInfo = MessagesInfoProjector(
        model = model.messagesInfo,
        dependencies = dependencies.messagesInfo(),
    )

    private val memoryInfo = MemoryInfoProjector(
        model = model.memoryInfo,
        dependencies = dependencies.memoryInfo(),
    )

    private val message = MessageProjector(
        dependencies = dependencies.message(),
        model = model.message,
    )

    @Composable
    internal fun Content(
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
                separator(
                    key = "main_crircle_state_messages_separator"
                )
                messagesInfo.content(
                    scope = this,
                )
                message.content(
                    scope = this,
                )
                separator(
                    key = "messages_info_memory_info_separator"
                )
                memoryInfo.content(
                    scope = this,
                )
            }
        }
    }
}
