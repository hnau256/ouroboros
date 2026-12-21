package org.hnau.ouroboros.koog

import ai.koog.prompt.executor.clients.LLMClient
import ai.koog.prompt.executor.clients.deepseek.DeepSeekLLMClient
import ai.koog.prompt.executor.clients.deepseek.DeepSeekModels
import ai.koog.prompt.executor.clients.modelsById
import ai.koog.prompt.executor.ollama.client.OllamaClient
import ai.koog.prompt.executor.ollama.client.OllamaModelCard
import ai.koog.prompt.executor.ollama.client.toLLModel
import ai.koog.prompt.llm.DeepSeekLLMProvider
import ai.koog.prompt.llm.LLMCapability
import ai.koog.prompt.llm.LLMProvider
import ai.koog.prompt.llm.LLModel
import ai.koog.prompt.llm.OllamaLLMProvider
import arrow.core.raise.result
import org.hnau.commons.kotlin.coroutines.runCatchingCancellable
import org.hnau.commons.kotlin.ifNull
import org.hnau.ouroboros.dto.llm.LLMProviderConnectionConfig
import org.hnau.ouroboros.dto.llm.ModelId
import org.hnau.ouroboros.dto.llm.fold

interface LLMProviderConnection {

    val llmProvider: LLMProvider

    val supportsManualModel: Boolean

    suspend fun getModel(
        id: ModelId,
    ): Result<LLModel>

    suspend fun <R> useClient(
        block: suspend (LLMClient) -> R,
    ): R

    suspend fun getModels(): Result<List<LLModel>>
}

private interface ClientProvider<C> {

    suspend fun <R> useClient(
        block: suspend (C) -> R,
    ): R
}

private fun <C : LLMClient> LLMProviderConnection(
    llmProvider: LLMProvider,
    createClient: () -> C,
    getModelOrNull: suspend (ClientProvider<C>, ModelId) -> LLModel?,
    getModelsOrThrow: suspend (ClientProvider<C>) -> List<LLModel>,
    supportsManualModel: Boolean,
): LLMProviderConnection = object : LLMProviderConnection {

    private val clientProvider: ClientProvider<C> = object : ClientProvider<C> {

        override suspend fun <R> useClient(
            block: suspend (C) -> R,
        ): R = createClient().use { client ->
            block(client)
        }
    }

    override val llmProvider: LLMProvider
        get() = llmProvider

    override val supportsManualModel: Boolean
        get() = supportsManualModel

    override suspend fun <R> useClient(
        block: suspend (LLMClient) -> R,
    ): R = clientProvider.useClient(block)

    override suspend fun getModels(): Result<List<LLModel>> = runCatchingCancellable {
        getModelsOrThrow(clientProvider)
    }

    override suspend fun getModel(
        id: ModelId,
    ): Result<LLModel> = result {
        runCatchingCancellable {
            getModelOrNull(clientProvider, id).ifNull {
                raise(IllegalStateException("Model ${id.id} not found"))
            }
        }.bind()
    }
}

fun LLMProviderConnectionConfig.toConnection(): LLMProviderConnection = fold(
    ifDeepSeek = { apiKey ->
        val provider = DeepSeekLLMProvider
        LLMProviderConnection(
            llmProvider = provider,
            createClient = {
                DeepSeekLLMClient(
                    apiKey = apiKey.value,
                )
            },
            supportsManualModel = false,
            getModelsOrThrow = { clientProvider ->
                clientProvider.useClient { client -> client.models() }
            },
            getModelOrNull = { _, modelId ->
                DeepSeekModels.modelsById()[modelId.id] ?: LLModel(
                    provider = provider,
                    id = modelId.id,
                    capabilities = listOf(
                        LLMCapability.Completion,
                        LLMCapability.Tools,
                        LLMCapability.Thinking,
                    )
                )
            },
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
            getModelsOrThrow = { clientProvider ->
                clientProvider.useClient { client ->
                    client
                        .getModels()
                        .map(OllamaModelCard::toLLModel)
                }
            },
            getModelOrNull = { clientProvider, id ->
                clientProvider.useClient { client ->
                    client
                        .getModelOrNull(
                            name = id.id,
                            pullIfMissing = true,
                        )
                        ?.toLLModel()
                }
            },
        )
    }
)