package org.hnau.ouroboros.ui.client.projector.status

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.List
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import org.hnau.commons.app.projector.fractal.SIcon
import org.hnau.commons.app.projector.fractal.SItem
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTableScope
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.instant
import org.hnau.ouroboros.ui.client.model.status.EventsInfoModel

class EventsInfoProjector(
    private val model: EventsInfoModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        val events: String = "Входящие события",
    )

    fun content(
        scope: SLazyTableScope,
    ) {
        scope.cell(
            key = "events_info",
        ) {
            val eventsCount = model
                .eventsCount
                .collectAsState()
                .value
            SPanel(
                modifier = Modifier.fillMaxWidth(),
                actionOrElseOrDisabled = ActionOrElse.instant {
                    model.openEvents()
                },
            ) {
                SItem(
                    startAccessory = {
                        SIcon(
                            Drawable.Vector(
                                Icons.Default.List,
                            )
                        )
                    },
                    topAccessory = {
                        SText(
                            text = dependencies
                                .strings
                                .events,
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
                        text = eventsCount.toString(),
                    )
                }
            }
        }
    }
}