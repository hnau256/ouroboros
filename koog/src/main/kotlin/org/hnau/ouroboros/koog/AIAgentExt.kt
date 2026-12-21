package org.hnau.ouroboros.koog

import ai.koog.agents.core.agent.AIAgent
import ai.koog.agents.core.agent.AIAgentBuilder
import ai.koog.prompt.executor.llms.MultiLLMPromptExecutor
import arrow.core.raise.result
import org.hnau.ouroboros.dto.llm.LLMConnectionConfig

suspend fun <T> LLMConnectionConfig.withAIAgentBuilder(
    block: suspend (AIAgentBuilder) -> T,
): Result<T> = result {

    val connection = connection.toConnection()

    val model = connection
        .getModel(modelId)
        .bind()

    connection.useClient { client ->
        AIAgent
            .builder()
            .promptExecutor(MultiLLMPromptExecutor(client))
            .llmModel(model)
            .let { builder -> block(builder) }
    }
}
