package org.hnau.bagent.llm.impl

import ai.koog.agents.core.tools.ToolDescriptor
import ai.koog.prompt.Prompt
import ai.koog.prompt.dsl.ModerationResult
import ai.koog.prompt.executor.model.PromptExecutor
import ai.koog.prompt.llm.LLModel
import ai.koog.prompt.message.Message
import ai.koog.prompt.streaming.StreamFrame
import kotlinx.coroutines.flow.Flow
import org.hnau.bagent.dto.llm.LLMConnectionConfig

/**
 * [PromptExecutor] that resolves the actual LLM client and model from the current
 * [LLMConnectionConfig] on every request, so a user can change the connection at runtime.
 */
class ConfigurablePromptExecutor(
    private val getConfig: suspend () -> LLMConnectionConfig?,
    private val notConfiguredMessage: String,
) : PromptExecutor() {

    override suspend fun execute(
        prompt: Prompt,
        model: LLModel,
        tools: List<ToolDescriptor>,
    ): Message.Assistant {
        val config = getConfig() ?: error(notConfiguredMessage)
        val (client, actualModel) = config.createClientWithModel()
        return try {
            client.execute(
                prompt = prompt,
                model = actualModel,
                tools = tools,
            )
        } finally {
            client.close()
        }
    }

    override fun executeStreaming(
        prompt: Prompt,
        model: LLModel,
        tools: List<ToolDescriptor>,
    ): Flow<StreamFrame> = throw UnsupportedOperationException("Streaming is not supported")

    override suspend fun moderate(
        prompt: Prompt,
        model: LLModel,
    ): ModerationResult = throw UnsupportedOperationException("Moderation is not supported")

    override fun close() = Unit
}
