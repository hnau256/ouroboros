package org.hnau.bagent.dialog.impl

import ai.koog.agents.chatMemory.feature.ChatMemory
import ai.koog.agents.chatMemory.feature.InMemoryChatHistoryProvider
import ai.koog.agents.core.agent.AIAgent
import ai.koog.agents.core.agent.singleRunStrategy
import ai.koog.prompt.dsl.prompt
import ai.koog.prompt.executor.clients.deepseek.DeepSeekModels
import org.hnau.bagent.dialog.api.ActiveDialogProcessor
import org.hnau.bagent.dialog.api.DialogTools
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.llm.impl.ConfigurablePromptExecutor
import kotlin.uuid.Uuid

fun createDialog(
    initialSystemPrompts: List<String>,
    tools: DialogTools,
    getLLMConnectionConfig: suspend () -> LLMConnectionConfig?,
    llmNotConfiguredMessage: String,
): ActiveDialogProcessor {
    val agent = AIAgent.builder()
        .promptExecutor(
            ConfigurablePromptExecutor(
                getConfig = getLLMConnectionConfig,
                notConfiguredMessage = llmNotConfiguredMessage,
            )
        )
        .llmModel(DeepSeekModels.DeepSeekV4Flash)
        .prompt(
            prompt(id = "dialog") {
                initialSystemPrompts.forEach { text -> system(text) }
            }
        )
        .toolRegistry(tools)
        .graphStrategy(singleRunStrategy())
        .install(ChatMemory) { config ->
            config.chatHistoryProvider = InMemoryChatHistoryProvider()
        }
        .build()

    return KoogDialog(
        agent = agent,
        sessionId = Uuid.random().toString(),
    )
}
