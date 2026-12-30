package org.hnau.ouroboros.processor.impl.circle.strategy

import ai.koog.agents.core.agent.AIAgentFunctionalStrategy
import ai.koog.agents.core.agent.context.AIAgentFunctionalContext
import ai.koog.prompt.message.Message
import ai.koog.prompt.message.MessagePart
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.ouroboros.processor.api.circle.CircleConfig
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.impl.changes.CircleChanges
import org.hnau.ouroboros.processor.impl.circle.tool.ToolInfo


internal class CircleStrategy internal constructor(
    private val dependencies: Dependencies,
) : AIAgentFunctionalStrategy<String, Unit> {

    @Pipe
    internal interface Dependencies {

        val circleConfig: CircleConfig

        val circleChanges: CircleChanges
    }

    override val name: String = "Circle"

    override suspend fun execute(
        context: AIAgentFunctionalContext,
        input: String
    ) {
        var iteration = 0
        val maxIterations = dependencies.circleConfig.maxIterations

        var response: Message.Assistant? = context.requestLLM(input)

        while (response != null) {

            if (iteration >= maxIterations) {
                error("Circle iteration limit ($maxIterations) exceeded")
            }

            iteration++

            response = executeIteration(
                context = context,
                previousResponse = response,
            )
        }
    }

    private suspend fun executeIteration(
        context: AIAgentFunctionalContext,
        previousResponse: Message.Assistant,
    ): Message.Assistant? {

        val calls = previousResponse
            .parts
            .filterIsInstance<MessagePart.Tool.Call>()

        if (calls.isEmpty()) {
            dependencies.circleChanges.applyUpdates()
            return null
        }

        val results = context.executeTools(calls)
        return context.sendToolResults(results)
    }

    internal val tools: List<KeyValue<ToolId, ToolInfo<*, *>>> = listOf(
        KeyValue(
            key = ReviewChangesTool.id,
            value = ReviewChangesTool.create(
                describeChanges = dependencies.circleChanges::describeUpdates,
            ),
        ),
    )
}
