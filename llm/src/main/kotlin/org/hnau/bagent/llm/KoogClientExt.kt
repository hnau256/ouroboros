package org.hnau.bagent.llm

import ai.koog.prompt.executor.clients.LLMClient
import ai.koog.prompt.executor.clients.deepseek.DeepSeekLLMClient
import ai.koog.prompt.executor.clients.deepseek.DeepSeekModels
import ai.koog.prompt.executor.ollama.client.OllamaClient
import ai.koog.prompt.executor.ollama.client.toLLModel
import ai.koog.prompt.llm.DeepSeekLLMProvider
import ai.koog.prompt.llm.LLModel
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.commons.kotlin.KeyValue

internal suspend fun LLMConnectionConfig.createClientWithModel(): KeyValue<LLMClient, LLModel> =
    when (this) {
        is LLMConnectionConfig.DeepSeek -> KeyValue(
            key = DeepSeekLLMClient(
                apiKey = apiKey.value,
            ),
            value = model
                ?.let(::resolveDeepSeekModel)
                ?: DeepSeekModels.DeepSeekV4Flash,
        )

        is LLMConnectionConfig.Ollama -> {
            val baseUrl = url ?: OllamaClient.DEFAULT_BASE_URL
            val client = OllamaClient(
                baseUrl = baseUrl,
            )
            val modelCard = client.getModelOrNull(name = model)
                ?: error("Model '$model' is not available in Ollama at $baseUrl")
            KeyValue(
                key = client,
                value = modelCard.toLLModel(),
            )
        }
    }

private fun resolveDeepSeekModel(
    id: String,
): LLModel = DeepSeekModels.models
    .firstOrNull { it.id == id }
    ?: LLModel(
        provider = DeepSeekLLMProvider,
        id = id,
    )
