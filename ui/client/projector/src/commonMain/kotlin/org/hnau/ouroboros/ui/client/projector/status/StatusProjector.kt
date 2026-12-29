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

class StatusProjector(
    private val scope: CoroutineScope,
    private val model: StatusModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings

        fun mainCircleState(
            strings: MainCircleStateProjector.Strings,
        ): MainCircleStateProjector.Dependencies

        fun messagesInfo(
            strings: MessagesInfoProjector.Strings,
        ): MessagesInfoProjector.Dependencies

        fun eventsInfo(
            strings: EventsInfoProjector.Strings,
        ): EventsInfoProjector.Dependencies

        fun memoryInfo(
            strings: MemoryInfoProjector.Strings,
        ): MemoryInfoProjector.Dependencies

        fun asyncsInfo(
            strings: AsyncsInfoProjector.Strings,
        ): AsyncsInfoProjector.Dependencies

        fun message(
            strings: MessageProjector.Strings,
        ): MessageProjector.Dependencies
    }

    data class Strings(
        val status: String = "Статус",
        val mainCircleState: MainCircleStateProjector.Strings = MainCircleStateProjector.Strings(),
        val messagesInfo: MessagesInfoProjector.Strings = MessagesInfoProjector.Strings(),
        val eventsInfo: EventsInfoProjector.Strings = EventsInfoProjector.Strings(),
        val memoryInfo: MemoryInfoProjector.Strings = MemoryInfoProjector.Strings(),
        val asyncsInfo: AsyncsInfoProjector.Strings = AsyncsInfoProjector.Strings(),
        val message: MessageProjector.Strings = MessageProjector.Strings(),
    )

    private val mainCircleState = MainCircleStateProjector(
        scope = scope,
        dependencies = dependencies.mainCircleState(
            strings = dependencies.strings.mainCircleState,
        ),
        model = model.mainCircleState,
    )

    private val messagesInfo = MessagesInfoProjector(
        model = model.messagesInfo,
        dependencies = dependencies.messagesInfo(
            strings = dependencies.strings.messagesInfo,
        ),
    )

    private val eventsInfo = EventsInfoProjector(
        model = model.eventsInfo,
        dependencies = dependencies.eventsInfo(
            strings = dependencies.strings.eventsInfo,
        ),
    )

    private val memoryInfo = MemoryInfoProjector(
        model = model.memoryInfo,
        dependencies = dependencies.memoryInfo(
            strings = dependencies.strings.memoryInfo,
        ),
    )

    private val asyncsInfo = AsyncsInfoProjector(
        model = model.asyncsInfo,
        dependencies = dependencies.asyncsInfo(
            strings = dependencies.strings.asyncsInfo,
        ),
    )

    private val message = MessageProjector(
        dependencies = dependencies.message(
            strings = dependencies.strings.message,
        ),
        model = model.message,
    )

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        SScreen(
            contentPadding = contentPadding,
            title = { SText(dependencies.strings.status) },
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
                    key = "messages_info_events_info_separator"
                )
                eventsInfo.content(
                    scope = this,
                )
                memoryInfo.content(
                    scope = this,
                )
                asyncsInfo.content(
                    scope = this,
                )
            }
        }
    }
}
