package org.hnau.ouroboros.processor.impl.circle

import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.Timestamped
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.ouroboros.processor.api.circle.Event
import org.hnau.ouroboros.processor.api.circle.EventsQueue
import org.hnau.ouroboros.processor.api.utils.uniqueOrIncreased
import org.hnau.ouroboros.processor.impl.storage.UserEventsStorage
import kotlin.time.Clock

internal class EventsQueueImpl(
    private val dependencies: Dependencies,
) {

    @Pipe
    internal interface Dependencies {

        val clock: Clock

        val eventsStorage: UserEventsStorage
    }

    private val mutex = Mutex()

    private val events: MutableStateFlow<List<Timestamped<Event>>> =
        dependencies.eventsStorage.initialEvents.toMutableStateFlowAsInitial()

    val api: EventsQueue = EventsQueue(
        events = events,
        add = { event -> add(event) },
    )

    internal suspend fun add(
        event: Event,
    ) {
        mutex.withLock {
            val timestamp = dependencies
                .clock
                .now()
                .uniqueOrIncreased(
                    other = events
                        .value
                        .map { timestampedEvent -> timestampedEvent.timestamp }
                        .toSet()
                )
            val timestampedEvent = Timestamped(
                timestamp = timestamp,
                value = event,
            )
            dependencies
                .eventsStorage
                .addToDB(timestampedEvent)
            events.update { current ->
                (current + timestampedEvent)
                    .sortedBy(Timestamped<*>::timestamp)
            }
        }
    }

    internal suspend fun remove(
        event: Timestamped<Event>,
    ) {
        mutex.withLock {
            dependencies
                .eventsStorage
                .removeFromDB(event.timestamp)
            events.update { current ->
                current.filter { timestampedEvent ->
                    timestampedEvent.timestamp != event.timestamp
                }
            }
        }
    }

    internal fun awaitFirstEvent(
        scope: CoroutineScope,
    ): Deferred<Timestamped<Event>> = events
        .value
        .firstOrNull()
        ?.let(::CompletableDeferred)
        ?: scope.async(start = CoroutineStart.UNDISPATCHED) {
            events
                .transform { queue ->
                    queue
                        .toNonEmptyListOrNull()
                        ?.let { nonEmptyQueue -> emit(nonEmptyQueue.head) }
                }
                .first()
        }
}