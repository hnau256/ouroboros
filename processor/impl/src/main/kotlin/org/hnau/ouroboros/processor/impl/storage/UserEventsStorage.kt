package org.hnau.ouroboros.processor.impl.storage

import org.hnau.commons.kotlin.Timestamped
import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.processor.api.circle.Event
import org.hnau.ouroboros.processor.api.storage.EventsStorage
import kotlin.time.Instant

internal data class UserEventsStorage(
    val initialEvents: List<Timestamped<Event>>,
    val addToDB: suspend (Timestamped<Event>) -> Unit,
    val removeFromDB: suspend (Instant) -> Unit,
)

internal suspend fun EventsStorage.bind(
    userId: UserId,
): UserEventsStorage = UserEventsStorage(
    initialEvents = read(userId),
    addToDB = { event -> addToDB(userId, event) },
    removeFromDB = { timestamp -> removeFromDB(userId, timestamp) },
)