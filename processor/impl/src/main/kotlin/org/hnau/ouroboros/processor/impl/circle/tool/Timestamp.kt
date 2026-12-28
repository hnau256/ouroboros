package org.hnau.ouroboros.processor.impl.circle.tool

import ai.koog.agents.core.tools.annotations.LLMDescription
import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
@LLMDescription(
    "An ISO 8601 timestamp with timezone, for example 2026-01-31T14:30:00Z",
)
internal data class Timestamp(
    internal val instant: Instant,
)
