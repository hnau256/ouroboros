package org.hnau.ouroboros.dto.llm

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold

@Fold
@Serializable
sealed interface LLMProviderConfig {

    val supportsManualModel: Boolean
        get() = false

    @Serializable
    @SerialName("deepseek")
    data class DeepSeek(
        val apiKey: ApiKey,
    ) : LLMProviderConfig

    @Serializable
    @SerialName("ollama")
    data class Ollama(
        val url: String? = null,
    ) : LLMProviderConfig {

        override val supportsManualModel: Boolean = true
    }
}