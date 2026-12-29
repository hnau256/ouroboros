package org.hnau.ouroboros.processor.impl.circle.strategy

import ai.koog.agents.core.agent.AIAgentFunctionalStrategy
import ai.koog.agents.core.agent.context.AIAgentFunctionalContext
import ai.koog.agents.core.environment.ReceivedToolResult
import ai.koog.agents.core.environment.ToolResultKind
import ai.koog.prompt.message.Message
import ai.koog.prompt.message.MessagePart
import ai.koog.serialization.kotlinx.toKoogJSONObject
import arrow.core.toNonEmptyListOrNull
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.dto.markdown.MarkDown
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

        (val finishCalls = first, val otherCalls = second) =
            calls.partition { it.tool == FinishTool.id.id }

        val otherResults = otherCalls
            .takeIf { callsToExecute -> callsToExecute.isNotEmpty() }
            ?.let { callsToExecute -> context.executeTools(callsToExecute) }
            ?: emptyList()

        if (finishCalls.size > 1) {
            return context.sendToolResults(
                otherResults + finishCallResult(
                    call = finishCalls.first(),
                    output = MarkDown("The finish tool must be called at most once per response."),
                    isSuccess = false,
                )
            )
        }

        val finishCall = finishCalls.singleOrNull()

        if (finishCall == null) {
            return otherResults.toNonEmptyListOrNull().foldNullable(
                ifNull = {
                    context.requestLLM(
                        "You must call the finish tool when you are done. " +
                                "Plain text does not end the circle.",
                    )
                },
                ifNotNull = { otherResults ->
                    context.sendToolResults(otherResults)
                }
            )
        }

        dependencies.circleChanges.applyUpdates()

        return null
    }

    private fun finishCallResult(
        call: MessagePart.Tool.Call,
        output: MarkDown,
        isSuccess: Boolean,
    ): ReceivedToolResult = ReceivedToolResult(
        id = call.id,
        tool = call.tool,
        toolArgs = call.argsJson.toKoogJSONObject(),
        toolDescription = null,
        output = output.text,
        resultKind = isSuccess.foldBoolean(
            ifTrue = { ToolResultKind.Success },
            ifFalse = { ToolResultKind.Failure(null) },
        ),
        result = null,
    )

    internal val tools: List<KeyValue<ToolId, ToolInfo<*, *>>> = listOf(
        KeyValue(
            key = FinishTool.id,
            value = FinishTool.createInfo(),
        ),
        KeyValue(
            key = ReviewChangesTool.id,
            value = ReviewChangesTool.create(
                describeChanges = dependencies.circleChanges::describeUpdates,
            ),
        ),
    )
}
