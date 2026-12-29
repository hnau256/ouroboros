package org.hnau.ouroboros.processor.api.circle

import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.kotlin.Timestamped

data class EventsQueue(
    val events: StateFlow<List<Timestamped<Event>>>,
    val add: suspend (Event) -> Unit,
) {

    companion object
}