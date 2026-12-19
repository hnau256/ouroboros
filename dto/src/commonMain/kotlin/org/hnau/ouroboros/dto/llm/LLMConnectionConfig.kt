package org.hnau.ouroboros.dto.llm

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold

@Fold
@Serializable
sealed interface LLMConnectionConfig {

    @Serializable
    @SerialName("deepseek")
    data class DeepSeek(
        val apiKey: ApiKey,
        val model: String? = null,
    ) : LLMConnectionConfig

    @Serializable
    @SerialName("ollama")
    data class Ollama(
        val url: String? = null,
        val model: String,
    ) : LLMConnectionConfig
}
