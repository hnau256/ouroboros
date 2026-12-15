package org.hnau.bagent.processor.circle.strategy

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
import org.hnau.bagent.db.ToolId
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.processor.changes.DeferredChanges
import org.hnau.bagent.processor.circle.CircleConfig
import org.hnau.bagent.processor.circle.tool.ToolInfo
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.foldNullable
import org.hnau.commons.kotlin.it


data class CircleStrategy(
    private val dependencies: Dependencies,
) : AIAgentFunctionalStrategy<String, Unit> {

    @Pipe
    interface Dependencies {

        val circleConfig: CircleConfig

        val strings: Strings

        val deferredChanges: DeferredChanges

        fun finishTool(
            strings: FinishTool.Strings,
        ): FinishTool.Dependencies
    }

    data class Strings(
        val iterationLimitExceeded: (limit: Int) -> MarkDown = { limit ->
            MarkDown("Circle iteration limit ($limit) exceeded")
        },
        val instruction: MarkDown = MarkDown(
            "When you are done, make sure memory is clean and ready for the next run, " +
                    "then call the finish tool. " +
                    "Plain text does not end the circle."
        ),
        val callAgain: MarkDown = MarkDown("Call finish again to confirm, or continue working."),
        val plainTextDoesNotEndCircle: MarkDown = MarkDown(
            "You must call the finish tool when you are done. Plain text does not end the circle."
        ),
        val mustBeCalledOnce: MarkDown = MarkDown(
            "The finish tool must be called at most once per response."
        ),
        val finishTool: FinishTool.Strings = FinishTool.Strings(),
    )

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
                error(dependencies.strings.iterationLimitExceeded(maxIterations))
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
                    output = dependencies.strings.mustBeCalledOnce,
                    isSuccess = false,
                )
            )
        }

        val finishCall = finishCalls.singleOrNull()

        if (finishCall == null) {
            return otherResults.toNonEmptyListOrNull().foldNullable(
                ifNull = {
                    context.requestLLM(
                        dependencies.strings.plainTextDoesNotEndCircle.text,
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
                dependencies.strings.callAgain,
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

    val prompt: MarkDown = dependencies.strings.instruction

    val tools: List<KeyValue<ToolId, ToolInfo<*, *>>> = listOf(
        KeyValue(
            key = FinishTool.id,
            value = FinishTool.createInfo(
                dependencies = dependencies.finishTool(
                    strings = dependencies.strings.finishTool,
                )
            )
        )
    )
}
