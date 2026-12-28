package org.hnau.ouroboros.processor.impl.circle.strategy

import ai.koog.agents.core.agent.AIAgentFunctionalStrategy
import ai.koog.agents.core.agent.context.AIAgentFunctionalContext
import ai.koog.agents.core.environment.ReceivedToolResult
import ai.koog.agents.core.environment.ToolResultKind
import ai.koog.prompt.message.Message
import ai.koog.prompt.message.MessagePart
import ai.koog.serialization.kotlinx.toKoogJSONObject
import arrow.core.Either
import arrow.core.left
import arrow.core.toNonEmptyListOrNull
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.foldNullable
import org.hnau.commons.kotlin.it
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.api.circle.CircleConfig
import org.hnau.ouroboros.processor.impl.changes.DeferredChanges
import org.hnau.ouroboros.processor.impl.circle.tool.ToolInfo


internal class CircleStrategy internal constructor(
    private val dependencies: Dependencies,
) : AIAgentFunctionalStrategy<String, Unit> {

    @Pipe
    internal interface Dependencies {

        val circleConfig: CircleConfig

        val deferredChanges: DeferredChanges
    }

    private data class NotFinished(
        val message: MarkDown,
        val isSuccess: Boolean,
    )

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

        val notFinished = tryFinish().fold(
            ifLeft = ::it,
            ifRight = { return null }
        )

        return context.sendToolResults(
            otherResults + finishCallResult(
                call = finishCall,
                output = notFinished.message,
                isSuccess = notFinished.isSuccess,
            )
        )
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

    private suspend fun tryFinish(): Either<NotFinished, Unit> {

        val notReviewedUpdates = dependencies
            .deferredChanges
            .getNotReviewedUpdatesAndMarkThemAsReviewed()

        if (notReviewedUpdates != null) {
            val message = listOf(
                notReviewedUpdates,
                MarkDown("Call finish again to confirm, or continue working."),
            ).joinToString(
                separator = "\n\n",
            ) { content ->
                content.text
            }.let(::MarkDown)
            return NotFinished(
                message = message,
                isSuccess = true,
            ).left()
        }

        return dependencies
            .deferredChanges
            .applyUpdates()
            .mapLeft { error ->
                NotFinished(
                    message = error,
                    isSuccess = false,
                )
            }
    }

    internal val tools: List<KeyValue<ToolId, ToolInfo<*, *>>> = listOf(
        KeyValue(
            key = FinishTool.id,
            value = FinishTool.createInfo(),
        )
    )
}
