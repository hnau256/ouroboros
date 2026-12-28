package org.hnau.ouroboros.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cells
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
    )

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        val messages = model
            .unreadMessages
            .collectAsState()
            .value
        SScreen(
            contentPadding = contentPadding,
            title = { SText(dependencies.strings.messages) },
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
            SLazyTable(
                orientation = Orientation.Vertical,
            ) {
                cells(
                    items = messages,
                    key = { message -> message.timestamp },
                ) { message ->
                    SPanel(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        SText(
                            text = message.value.text,
                        )
                    }
                }
            }
        }
    }
}
