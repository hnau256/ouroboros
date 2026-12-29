package org.hnau.ouroboros.ui.client.model.events

import arrow.core.NonEmptyList
import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.stickNotNull
import org.hnau.ouroboros.ui.common.EventsState
import kotlin.time.Instant

class EventsModel(
    private val scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val eventsState: EventsState
    }

    data class Event(
        val timestamp: Instant,
        val content: String,
    )

    val events: StateFlow<StateFlow<NonEmptyList<Event>>?> =
        dependencies
            .eventsState
            .events
            .state
            .mapState(
                scope = scope,
            ) { events ->
                events
                    .map { (val timestamp = key, val event = value) ->
                        Event(
                            timestamp = timestamp,
                            content = event.content,
                        )
                    }
                    .sortedBy(Event::timestamp)
                    .toNonEmptyListOrNull()
            }
            .stickNotNull(
                scope = scope,
            )

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}