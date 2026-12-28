package org.hnau.ouroboros.ui.client.projector.status

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.separator
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.ui.client.model.status.StatusModel
import org.hnau.ouroboros.ui.client.projector.Localization

class StatusProjector(
    private val scope: CoroutineScope,
    private val model: StatusModel,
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
            title = { SText(dependencies.localization.status) },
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
