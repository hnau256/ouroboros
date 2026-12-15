package org.hnau.bagent.processor.circle.async

import ai.koog.agents.core.tools.annotations.LLMDescription
import kotlinx.serialization.Serializable

private const val DescriptionLlmDescription: String =
    "A short, unique label for this async task, used to recognize it when it completes. " +
            "Do not put plans or instructions here; record them in memory."

private const val ValueLlmDescription: String = "The tool arguments."

@Serializable
data class Described<out T>(
    @LLMDescription(DescriptionLlmDescription)
    val description: String,
    @LLMDescription(ValueLlmDescription)
    val value: T,
)
