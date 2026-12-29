package org.hnau.ouroboros.ui.common

import kotlinx.serialization.Serializable
import org.hnau.ouroboros.processor.api.circle.Event
import org.hnau.remotestate.common.RemoteMap
import kotlin.time.Instant

@Serializable
data class EventsState(
    val events: RemoteMap<Instant, Event>,
)