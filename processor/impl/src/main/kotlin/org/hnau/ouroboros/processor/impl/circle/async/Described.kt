package org.hnau.ouroboros.processor.impl.circle.async

import ai.koog.agents.core.tools.annotations.LLMDescription
import kotlinx.serialization.Serializable

@Serializable
internal data class Described<out T>(
    @LLMDescription(
        "A short, unique label for this async task, used to recognize it when it completes. " +
                "Do not put plans or instructions here; record them in memory.",
    )
    val description: String,
    @LLMDescription("The tool arguments.")
    val value: T,
)
