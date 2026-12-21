package org.hnau.ouroboros.dto.llm

import kotlinx.serialization.Serializable

@Serializable
data class LLMConnectionConfig(
    val provider: LLMProviderConfig,
    val modelId: ModelId,
)
