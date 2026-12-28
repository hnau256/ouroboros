package org.hnau.ouroboros.processor.api.circle

import org.hnau.ouroboros.dto.markdown.MarkDown
import kotlin.time.Instant

data class AlarmToolStrings(
    val description: MarkDown = MarkDown(
        "Set an alarm for the given time. " +
                "When it fires, the result is delivered as a new event.",
    ),
    val argumentDescription: (Instant) -> MarkDown = { instant ->
        MarkDown("Alarm at $instant")
    },
    val responseDescription: (Instant) -> MarkDown = { instant ->
        MarkDown("Alarm fired at $instant.")
    },
)
