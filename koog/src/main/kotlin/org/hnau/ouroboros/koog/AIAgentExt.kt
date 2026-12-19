package org.hnau.ouroboros.koog

import ai.koog.agents.core.agent.AIAgent
import ai.koog.agents.core.agent.AIAgentBuilder
import ai.koog.prompt.executor.llms.MultiLLMPromptExecutor
import org.hnau.ouroboros.dto.llm.LLMConnectionConfig

suspend fun <T> LLMConnectionConfig.withAIAgentBuilder(
    block: suspend (AIAgentBuilder) -> T,
): T {
    (val client = key, val model = value) = createClientWithModel()
    return MultiLLMPromptExecutor(client).use { executor ->
        val builder = AIAgent
            .builder()
            .promptExecutor(executor)
            .llmModel(model)
        block(builder)
    }
}
