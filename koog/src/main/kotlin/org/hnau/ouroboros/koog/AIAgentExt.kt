package org.hnau.ouroboros.koog

import ai.koog.agents.core.agent.AIAgent
import ai.koog.agents.core.agent.AIAgentBuilder
import ai.koog.prompt.executor.llms.MultiLLMPromptExecutor
import ai.koog.prompt.llm.LLMCapability
import ai.koog.prompt.llm.LLModel
import org.hnau.ouroboros.dto.llm.LLMConnectionConfig

suspend fun <T> LLMConnectionConfig.withAIAgentBuilder(
    block: suspend (AIAgentBuilder) -> T,
): T {
    val connection = connection.toConnection()
    return connection.useClient { client ->
        AIAgent
            .builder()
            .apply {
                promptExecutor(MultiLLMPromptExecutor(client))
                modelId?.let { id ->
                    llmModel(
                        LLModel(
                            provider = connection.llmProvider,
                            id = id.id,
                            capabilities = listOf(
                                LLMCapability.Completion,
                                LLMCapability.Tools,
                            )
                        )
                    )
                }
            }
            .let { agentBuilder ->
                block(agentBuilder)
            }
    }
}
