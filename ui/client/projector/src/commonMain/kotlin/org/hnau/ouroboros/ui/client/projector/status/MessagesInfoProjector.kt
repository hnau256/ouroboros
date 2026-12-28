package org.hnau.ouroboros.ui.client.projector.status

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import org.hnau.commons.app.projector.fractal.SIcon
import org.hnau.commons.app.projector.fractal.SItem
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.context.FContext
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTableScope
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.fractal.utils.Mood
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.instant
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.ouroboros.ui.client.model.status.MessagesInfoModel

class MessagesInfoProjector(
    private val model: MessagesInfoModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        val messages: String = "Сообщения",
    )

    fun content(
        scope: SLazyTableScope,
    ) {
        scope.cell(
            key = "messages_info",
        ) {
            val unreadMessagesCount = model
                .unreadMessagesCount
                .collectAsState()
                .value
            FContext(
                update = {
                    copy(
                        mood = (unreadMessagesCount > 0).foldBoolean(
                            ifTrue = { Mood.Active() },
                            ifFalse = { Mood.default },
                        )
                    )
                }
            ) {
                SPanel(
                    modifier = Modifier.fillMaxWidth(),
                    actionOrElseOrDisabled = ActionOrElse.instant {
                        model.openMessages()
                    },
                ) {
                    SItem(
                        startAccessory = {
                            SIcon(
                                Drawable.Vector(
                                    Icons.Default.Notifications,
                                )
                            )
                        },
                        topAccessory = {
                            SText(
                                text = dependencies
                                    .strings
                                    .messages,
                            )
                        },
                        endAccessory = {
                            SIcon(
                                Drawable.Vector(
                                    Icons.Default.ChevronRight,
                                )
                            )
                        },
                    ) {
                        SText(
                            text = unreadMessagesCount.toString(),
                        )
                    }
                }
            }
        }
    }
}
