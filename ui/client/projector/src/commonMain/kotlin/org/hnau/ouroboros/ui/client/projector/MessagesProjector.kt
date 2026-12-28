package org.hnau.ouroboros.ui.client.projector

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import kotlinx.coroutines.CoroutineScope
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cells
import org.hnau.commons.app.projector.uikit.state.NullableStateContent
import org.hnau.commons.app.projector.uikit.transition.TransitionSpec
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.ui.client.model.messages.MessagesModel

class MessagesProjector(
    scope: CoroutineScope,
    private val model: MessagesModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        val messages: String = "Сообщения",
        val messagesEmpty: String = "Сообщения отсутствуют",
    )

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        val strings = dependencies.strings
        SScreen(
            contentPadding = contentPadding,
            title = { SText(strings.messages) },
            actions = {
                Action(
                    actionOrElseOrDisabled = model
                        .markAllAsRead
                        .collectAsState()
                        .value,
                    titleOrIcon = TitleOrIcon.Icon(
                        Drawable.Vector(Icons.Default.DoneAll),
                    ),
                )
            },
        ) {
            model
                .unreadMessages
                .collectAsState()
                .value
                .NullableStateContent(
                    transitionSpec = TransitionSpec.rememberCrossfade(),
                    nullContent = {
                        Box(
                            contentAlignment = Alignment.Center,
                        ) {
                            SPanel {
                                SText(strings.messagesEmpty)
                            }
                        }
                    },
                ) { nonEmptyMessagesStateFlow ->
                    val nonEmptyMessages by nonEmptyMessagesStateFlow.collectAsState()
                    SLazyTable(
                        orientation = Orientation.Vertical,
                    ) {
                        cells(
                            items = nonEmptyMessages,
                            key = { message -> message.timestamp },
                        ) { message ->
                            SPanel {
                                SText(
                                    text = message.value.text,
                                )
                            }
                        }
                    }
                }
        }
    }
}
