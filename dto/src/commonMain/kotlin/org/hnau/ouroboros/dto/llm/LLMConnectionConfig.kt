package org.hnau.ouroboros.dto.llm

import kotlinx.serialization.Serializable

@Serializable
data class LLMConnectionConfig(
    val connection: LLMProviderConnectionConfig,
    val modelId: ModelId?,
)
