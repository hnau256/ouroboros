package org.hnau.ouroboros.ui.client.model.events

data class EventsOpener(
    val openEvents: () -> Unit,
)