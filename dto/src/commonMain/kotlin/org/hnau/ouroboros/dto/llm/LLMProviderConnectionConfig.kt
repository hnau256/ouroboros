package org.hnau.ouroboros.dto.llm

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold

@Fold
@Serializable
sealed interface LLMProviderConnectionConfig {

    @Serializable
    @SerialName("deepseek")
    data class DeepSeek(
        val apiKey: ApiKey,
    ) : LLMProviderConnectionConfig

    @Serializable
    @SerialName("ollama")
    data class Ollama(
        val url: String? = null,
    ) : LLMProviderConnectionConfig
}