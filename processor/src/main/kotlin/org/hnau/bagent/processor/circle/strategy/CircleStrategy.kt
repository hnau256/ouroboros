package org.hnau.bagent.processor.circle.strategy

import ai.koog.agents.core.agent.AIAgentFunctionalStrategy
import ai.koog.agents.core.agent.context.AIAgentFunctionalContext
import ai.koog.agents.core.environment.ReceivedToolResult
import ai.koog.agents.core.environment.ToolResultKind
import ai.koog.agents.core.tools.ToolRegistry
import ai.koog.prompt.message.Message
import ai.koog.prompt.message.MessagePart
import ai.koog.serialization.kotlinx.toKoogJSONObject
import arrow.core.Either
import arrow.core.left
import arrow.core.toNonEmptyListOrNull
import org.hnau.bagent.processor.circle.CircleConfig
import org.hnau.bagent.i18n.CircleStrings
import org.hnau.bagent.i18n.FinishStrings
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.processor.changes.DeferredChanges
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.foldNullable
import org.hnau.commons.kotlin.it


data class CircleStrategy(
    private val dependencies: Dependencies,
) : AIAgentFunctionalStrategy<String, Unit> {

    @Pipe
    interface Dependencies {

        val circleConfig: CircleConfig

        val circleStrings: CircleStrings

        val deferredChanges: DeferredChanges

        fun finishTool(
            finishStrings: FinishStrings,
        ): FinishTool.Dependencies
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

            iteration++
            if (iteration >= maxIterations) {
                error(dependencies.circleStrings.iterationLimitExceeded(maxIterations))
            }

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
            calls.partition { it.tool == FinishTool.NAME }

        val finishCall = finishCalls.singleOrNull()

        val otherResults = otherCalls
            .takeIf { callsToExecute -> callsToExecute.isNotEmpty() }
            ?.let { callsToExecute -> context.executeTools(callsToExecute) }
            ?: emptyList()

        if (finishCall == null) {
            return otherResults.toNonEmptyListOrNull().foldNullable(
                ifNull = {
                    context.requestLLM(
                        dependencies.circleStrings.finish.plainTextDoesNotEndCircle.text,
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

        val toolResult = ReceivedToolResult(
            id = finishCall.id,
            tool = finishCall.tool,
            toolArgs = finishCall.argsJson.toKoogJSONObject(),
            toolDescription = null,
            output = notFinished.message.text,
            resultKind = notFinished.isSuccess.foldBoolean(
                ifTrue = { ToolResultKind.Success },
                ifFalse = { ToolResultKind.Failure(null) },
            ),
            result = null,
        )

        return context.sendToolResults(otherResults + toolResult)
    }

    private suspend fun tryFinish(): Either<NotFinished, Unit> {

        val notReviewedUpdates = dependencies
            .deferredChanges
            .getNotReviewedUpdatesAndMarkThemAsReviewed()

        if (notReviewedUpdates != null) {
            val message = listOf(
                notReviewedUpdates,
                dependencies.circleStrings.finish.callAgain,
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

    val prompt: MarkDown = dependencies.circleStrings.finish.instruction

    val tools = ToolRegistry {
        tool(
            FinishTool(
                dependencies = dependencies.finishTool(
                    finishStrings = dependencies.circleStrings.finish,
                ),
            ),
        )
    }
}