package org.hnau.bagent.dialog.impl

import ai.koog.agents.core.agent.AIAgent
import ai.koog.agents.core.agent.functionalStrategy
import ai.koog.agents.core.environment.ReceivedToolResult
import ai.koog.agents.core.environment.ToolResultKind
import ai.koog.prompt.dsl.prompt
import ai.koog.prompt.executor.clients.deepseek.DeepSeekModels
import ai.koog.prompt.message.MessagePart
import ai.koog.serialization.kotlinx.toKoogJSONObject
import org.hnau.bagent.dialog.api.CircleConfig
import org.hnau.bagent.dialog.api.CircleStrings
import org.hnau.bagent.dialog.api.DeferredChanges
import org.hnau.bagent.dialog.api.DialogTools
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.llm.impl.ConfigurablePromptExecutor
import org.hnau.bagent.memory.api.MemoryRecordsWithNew
import org.hnau.bagent.memory.api.MemoryStorage
import org.hnau.commons.kotlin.foldBoolean
import kotlin.uuid.Uuid

suspend fun runCircle(
    records: MemoryRecordsWithNew,
    memoryStorage: MemoryStorage,
    strings: CircleStrings,
    config: CircleConfig,
    tools: DialogTools,
    getLLMConnectionConfig: suspend () -> LLMConnectionConfig?,
) {
    val memory = CircleMemoryHolder(CircleMemory.from(records))

    val deferredChanges: List<DeferredChanges> = listOf(
        CircleMemoryDeferredChanges(
            memory = memory,
            storage = memoryStorage,
            strings = strings,
        )
    )

    val userPrompt = buildString {
        append(strings.prompt.memory(memory.value.old, memory.value.new.toList()).text)
        appendLine()
        appendLine()
        append(strings.prompt.instruction.text)
    }

    val strategy = functionalStrategy<Unit, Unit>("circle") {
        var response = requestLLM(userPrompt)
        var iterations = 0
        while (true) {
            check(++iterations <= config.maxIterations) {
                "Circle iteration limit (${config.maxIterations}) exceeded"
            }

            val calls = response.parts.filterIsInstance<MessagePart.Tool.Call>()
            val finishCall = calls.find { call -> call.tool == FINISH_TOOL_NAME }

            if (finishCall == null) {
                calls.isEmpty().foldBoolean(
                    ifTrue = {
                        response = requestLLM(strings.prompt.plainTextDoesNotEndCircle.text)
                    },
                    ifFalse = {
                        response = sendToolResults(executeTools(calls))
                    },
                )
                continue
            }

            if (calls.size > 1) {
                val otherResults = executeTools(calls.filter { call -> call.tool != FINISH_TOOL_NAME })
                val finishResult = finishToolResult(
                    call = finishCall,
                    output = strings.finish.mustBeAlone.text,
                    success = false,
                )
                response = sendToolResults(otherResults + finishResult)
                continue
            }

            val reviews = deferredChanges.mapNotNull { changes -> changes.getNotReviewedUpdates() }
            if (reviews.isNotEmpty()) {
                val summary = MarkDown(
                    reviews.joinToString(separator = "\n\n") { review -> review.text }
                )
                response = sendToolResults(
                    listOf(
                        finishToolResult(
                            call = finishCall,
                            output = summary.text,
                            success = true,
                        )
                    )
                )
                continue
            }

            deferredChanges.forEach { changes -> changes.applyUpdates() }
            return@functionalStrategy Unit
        }
    }

    val agent = AIAgent.builder()
        .promptExecutor(
            ConfigurablePromptExecutor(
                getConfig = getLLMConnectionConfig,
                notConfiguredMessage = strings.prompt.llmNotConfigured.text,
            )
        )
        .llmModel(DeepSeekModels.DeepSeekV4Flash)
        .prompt(
            prompt(id = "circle") {
                system(strings.prompt.system.text)
            }
        )
        .toolRegistry(createCircleTools(memory, strings, tools))
        .functionalStrategy(strategy)
        .build()

    agent.run(
        agentInput = Unit,
        sessionId = Uuid.random().toString(),
    )
}

private fun finishToolResult(
    call: MessagePart.Tool.Call,
    output: String,
    success: Boolean,
): ReceivedToolResult = ReceivedToolResult(
    id = call.id,
    tool = call.tool,
    toolArgs = call.argsJson.toKoogJSONObject(),
    toolDescription = null,
    output = output,
    resultKind = success.foldBoolean(
        ifTrue = { ToolResultKind.Success },
        ifFalse = { ToolResultKind.Failure(null) },
    ),
    result = null,
)
