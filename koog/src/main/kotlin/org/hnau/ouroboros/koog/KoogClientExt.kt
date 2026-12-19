package org.hnau.ouroboros.koog

import ai.koog.prompt.executor.clients.LLMClient
import ai.koog.prompt.executor.clients.deepseek.DeepSeekLLMClient
import ai.koog.prompt.executor.clients.deepseek.DeepSeekModels
import ai.koog.prompt.executor.ollama.client.OllamaClient
import ai.koog.prompt.executor.ollama.client.toLLModel
import ai.koog.prompt.llm.DeepSeekLLMProvider
import ai.koog.prompt.llm.LLModel
import org.hnau.ouroboros.dto.llm.LLMConnectionConfig
import org.hnau.ouroboros.dto.llm.fold
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.ifNull

internal suspend fun LLMConnectionConfig.createClientWithModel(): KeyValue<LLMClient, LLModel> =
    fold(
        ifDeepSeek = { apiKey, model ->
            KeyValue(
                key = DeepSeekLLMClient(
                    apiKey = apiKey.value,
                ),
                value = model
                    ?.let { id ->
                        DeepSeekModels.models
                            .firstOrNull { it.id == id }
                            ?: LLModel(
                                provider = DeepSeekLLMProvider,
                                id = id,
                            )
                    }
                    ?: DeepSeekModels.DeepSeekV4Flash,
            )
        },
        ifOllama = { url, model ->
            val baseUrl = url ?: OllamaClient.DEFAULT_BASE_URL
            val client = OllamaClient(
                baseUrl = baseUrl,
            )
            KeyValue(
                key = client,
                value = client
                    .getModelOrNull(
                        name = model,
                        pullIfMissing = true,
                    )
                    .ifNull { error("Model '$model' is not available in Ollama at $baseUrl") }
                    .toLLModel(),
            )
        },
    )
