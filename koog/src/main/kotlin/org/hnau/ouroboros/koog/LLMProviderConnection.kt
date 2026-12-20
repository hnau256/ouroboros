package org.hnau.ouroboros.koog

import ai.koog.prompt.executor.clients.LLMClient
import ai.koog.prompt.executor.clients.deepseek.DeepSeekLLMClient
import ai.koog.prompt.executor.ollama.client.OllamaClient
import ai.koog.prompt.executor.ollama.client.OllamaModelCard
import ai.koog.prompt.executor.ollama.client.toLLModel
import ai.koog.prompt.llm.DeepSeekLLMProvider
import ai.koog.prompt.llm.LLMProvider
import ai.koog.prompt.llm.LLModel
import ai.koog.prompt.llm.OllamaLLMProvider
import arrow.core.Either
import org.hnau.ouroboros.dto.llm.LLMProviderConnectionConfig
import org.hnau.ouroboros.dto.llm.fold

interface LLMProviderConnection {

    val llmProvider: LLMProvider

    val supportsManualModel: Boolean

    suspend fun <R> useClient(
        block: suspend (LLMClient) -> R,
    ): R

    suspend fun getModels(): Either<Throwable, List<LLModel>>
}

private fun <C : LLMClient> LLMProviderConnection(
    llmProvider: LLMProvider,
    createClient: () -> C,
    getModelsOrThrow: suspend (C) -> List<LLModel>,
    supportsManualModel: Boolean,
): LLMProviderConnection = object : LLMProviderConnection {

    override val llmProvider: LLMProvider
        get() = llmProvider

    override val supportsManualModel: Boolean
        get() = supportsManualModel

    private suspend fun <R> useTypedClient(
        block: suspend (C) -> R,
    ): R = createClient().use { client -> block(client) }

    override suspend fun <R> useClient(
        block: suspend (LLMClient) -> R,
    ): R = useTypedClient(block)

    override suspend fun getModels(): Either<Throwable, List<LLModel>> = Either.catch {
        useTypedClient { client ->
            getModelsOrThrow(client)
        }
    }
}

fun LLMProviderConnectionConfig.toConnection(): LLMProviderConnection = fold(
    ifDeepSeek = { apiKey ->
        LLMProviderConnection(
            llmProvider = DeepSeekLLMProvider,
            createClient = {
                DeepSeekLLMClient(
                    apiKey = apiKey.value,
                )
            },
            supportsManualModel = false,
            getModelsOrThrow = { client -> client.models() },
        )
    },
    ifOllama = { urlOrNull ->
        LLMProviderConnection(
            llmProvider = OllamaLLMProvider,
            createClient = {
                val baseUrl = urlOrNull ?: OllamaClient.DEFAULT_BASE_URL
                OllamaClient(
                    baseUrl = baseUrl,
                )
            },
            supportsManualModel = true,
            getModelsOrThrow = { client ->
                client
                    .getModels()
                    .map(OllamaModelCard::toLLModel)
            },
        )
    }
)