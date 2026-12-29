package org.hnau.ouroboros.ui.client.projector.events

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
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
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.ui.client.model.events.EventsModel

class EventsProjector(
    scope: CoroutineScope,
    private val model: EventsModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        val events: String = "Входящие события",
        val eventsEmpty: String = "Очередь событий пуста",
    )

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        val strings = dependencies.strings
        SScreen(
            contentPadding = contentPadding,
            title = { SText(strings.events) },
        ) {
            model
                .events
                .collectAsState()
                .value
                .NullableStateContent(
                    transitionSpec = TransitionSpec.rememberCrossfade(),
                    nullContent = {
                        Box(
                            contentAlignment = Alignment.Center,
                        ) {
                            SPanel {
                                SText(strings.eventsEmpty)
                            }
                        }
                    },
                ) { nonEmptyEventsStateFlow ->
                    val nonEmptyEvents by nonEmptyEventsStateFlow.collectAsState()
                    SLazyTable(
                        orientation = Orientation.Vertical,
                    ) {
                        cells(
                            items = nonEmptyEvents,
                            key = { event -> event.timestamp },
                        ) { event ->
                            SPanel {
                                SText(
                                    text = event.content,
                                )
                            }
                        }
                    }
                }
        }
    }
}