package org.hnau.ouroboros.ui.client.model.status

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.ouroboros.ui.client.model.events.EventsOpener
import org.hnau.ouroboros.ui.common.LoggedState

class EventsInfoModel(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val eventsOpener: EventsOpener

        val loggedState: LoggedState
    }

    val eventsCount: StateFlow<Int> = dependencies
        .loggedState
        .events
        .events
        .state
        .mapState(scope) { events ->
            events.size
        }

    fun openEvents() {
        dependencies.eventsOpener.openEvents()
    }
}