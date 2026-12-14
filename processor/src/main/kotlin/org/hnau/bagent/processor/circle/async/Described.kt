package org.hnau.bagent.processor.circle.async

import ai.koog.agents.core.tools.annotations.LLMDescription
import kotlinx.serialization.Serializable

@Serializable
data class Described<out T>(
    @LLMDescription(
        "A short description of the task shown to the user, for example \"Wake the user up\".",
    )
    val description: String,
    @LLMDescription("The tool arguments.")
    val value: T,
)
