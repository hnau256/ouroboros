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
import org.hnau.ouroboros.dto.llm.LLMProviderConfig
import org.hnau.ouroboros.dto.llm.ModelId
import org.hnau.ouroboros.dto.llm.fold

interface LLMConnection {

    val llmProvider: LLMProvider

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

private fun <C : LLMClient> LLMConnection(
    llmProvider: LLMProvider,
    createClient: () -> C,
    getModelOrNull: suspend (ClientProvider<C>, ModelId) -> LLModel?,
    getModelsOrThrow: suspend (ClientProvider<C>) -> List<LLModel>,
): LLMConnection = object : LLMConnection {

    private val clientProvider: ClientProvider<C> = object : ClientProvider<C> {

        override suspend fun <R> useClient(
            block: suspend (C) -> R,
        ): R = createClient().use { client ->
            block(client)
        }
    }

    override val llmProvider: LLMProvider
        get() = llmProvider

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

fun LLMProviderConfig.toConnection(): LLMConnection = fold(
    ifDeepSeek = { apiKey ->
        val provider = DeepSeekLLMProvider
        LLMConnection(
            llmProvider = provider,
            createClient = {
                DeepSeekLLMClient(
                    apiKey = apiKey.value,
                )
            },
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
        LLMConnection(
            llmProvider = OllamaLLMProvider,
            createClient = {
                val baseUrl = urlOrNull ?: OllamaClient.DEFAULT_BASE_URL
                OllamaClient(
                    baseUrl = baseUrl,
                )
            },
            getModelsOrThrow = { clientProvider ->
                clientProvider.useClient { client ->
                    client
                        .getModels()
                        .map(OllamaModelCard::toLLModelLocal)
                }
            },
            getModelOrNull = { clientProvider, id ->
                clientProvider.useClient { client ->
                    client
                        .getModelOrNull(id.id)
                        ?.toLLModelLocal()
                }
            },
        )
    }
)

@Deprecated("Use toLLModel() from koog after will be fixed")
private fun OllamaModelCard.toLLModelLocal(): LLModel = LLModel(
    provider = OllamaLLMProvider,
    id = name,
    capabilities = capabilities,
    contextLength = contextLength ?: 4096,
)