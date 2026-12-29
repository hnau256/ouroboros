package org.hnau.ouroboros.processor.api.storage

import org.hnau.commons.kotlin.Timestamped
import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.processor.api.circle.Event
import kotlin.time.Instant

data class EventsStorage(
    val read: suspend (userId: UserId) -> List<Timestamped<Event>>,
    val addToDB: suspend (userId: UserId, event: Timestamped<Event>) -> Unit,
    val removeFromDB: suspend (userId: UserId, timestamp: Instant) -> Unit,
) {

    companion object
}