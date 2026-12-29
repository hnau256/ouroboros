package org.hnau.ouroboros.processor.impl.circle

import ai.koog.agents.core.tools.ToolRegistry
import arrow.core.raise.context.bind
import arrow.core.raise.context.result
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.Timestamped
import org.hnau.commons.kotlin.coroutines.runCatchingCancellable
import org.hnau.ouroboros.dto.llm.LLMConnectionConfig
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.koog.withAIAgentBuilder
import org.hnau.ouroboros.processor.api.circle.Event
import org.hnau.ouroboros.processor.api.memory.MemoryRecord
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.api.user.UserPrompt
import org.hnau.ouroboros.processor.impl.asciikey.AsciiKeyAllocator
import org.hnau.ouroboros.processor.impl.async.AsyncProcessor
import org.hnau.ouroboros.processor.impl.changes.CompositeDeferredChanges
import org.hnau.ouroboros.processor.impl.changes.DeferredChanges
import org.hnau.ouroboros.processor.impl.circle.memory.CircleMemory
import org.hnau.ouroboros.processor.impl.circle.strategy.CircleStrategy
import org.hnau.ouroboros.processor.impl.circle.tool.ToolInfo
import org.hnau.ouroboros.processor.impl.circle.tool.createTool
import kotlin.time.Clock
import kotlin.uuid.Uuid

internal data object MainCircleIteration {

    @Pipe
    internal interface Dependencies {

        val asyncProcessor: AsyncProcessor

        val llmConnectionConfig: LLMConnectionConfig

        val mainCircleUserPrompt: UserPrompt?

        val mailbox: MailboxImpl

        fun circleMemory(): CircleMemory.Dependencies

        fun circleStrategy(
            deferredChanges: DeferredChanges,
        ): CircleStrategy.Dependencies
    }

    internal suspend fun launch(
        dependencies: Dependencies,
        event: Timestamped<Event>,
        initialMemoryState: List<MemoryRecord>,
        updateMemory: suspend (
            records: List<MemoryRecord>,
        ) -> Unit,
    ): Result<Unit> = result {

        val asciiKeyAllocator = AsciiKeyAllocator()

        val memory = CircleMemory(
            initialRecords = initialMemoryState,
            asciiKeyAllocator = asciiKeyAllocator,
            dependencies = dependencies.circleMemory(),
            updateMemory = updateMemory,
        )

        val circleAsyncRegistry = dependencies
            .asyncProcessor
            .createCircleProcessor(
                asciiKeyAllocator = asciiKeyAllocator,
            )

        val deferredChanges: DeferredChanges = CompositeDeferredChanges(
            parts = listOf(
                KeyValue(
                    key = CirclePrompt.MemoryTitle,
                    value = memory.deferredChanges,
                ),
                KeyValue(
                    key = "Scheduled async tasks",
                    value = circleAsyncRegistry,
                )
            )
        )

        val circleStrategy = CircleStrategy(
            dependencies = dependencies.circleStrategy(
                deferredChanges = deferredChanges,
            ),
        )

        val circleUserMessage = listOf(
            KeyValue(
                key = "Now",
                value = MarkDown("Current time: ${Clock.System.now()} (UTC)."),
            ),
            KeyValue(
                key = "Incoming event",
                value = MarkDown(
                    "Received at: ${event.timestamp} (UTC).\n" +
                            event.value.content
                ),
            ),
            KeyValue(
                key = CirclePrompt.MemoryTitle,
                value = memory.stateDescription,
            ),
            KeyValue(
                key = "Active async tasks",
                value = circleAsyncRegistry.stateDescription,
            ),
        ).toPrompt()

        val tools = listOf(
            memory.tools,
            circleStrategy.tools,
            circleAsyncRegistry.tools,
            dependencies.mailbox.tools,
        )
            .flatten()
            .let { list ->
                val result = mutableMapOf<ToolId, ToolInfo<*, *>>()
                list.forEach { (val id = key, val info = value) ->
                    if (result.contains(id)) {
                        error("Duplicated tool id: ${id.id}")
                    }
                    result[id] = info
                }
                result
            }
            .let { map ->
                ToolRegistry {
                    map.forEach { (val id = key, val info = value) ->
                        tool(
                            info.createTool(
                                id = id,
                            )
                        )
                    }
                }
            }

        val systemPrompt = listOfNotNull(
            CirclePrompt.System.text,
            dependencies
                .mainCircleUserPrompt
                ?.markDown
                ?.text
                ?.trim()
                ?.takeIf(String::isNotEmpty),
        ).joinToString(separator = "\n\n")

        dependencies
            .llmConnectionConfig
            .withAIAgentBuilder { aiAgentBuilder ->
                runCatchingCancellable {
                    aiAgentBuilder
                        .systemPrompt(systemPrompt)
                        .toolRegistry(tools)
                        .functionalStrategy(circleStrategy)
                        .build()
                        .run(
                            agentInput = circleUserMessage.text,
                            sessionId = Uuid.random().toString(),
                        )
                }.bind()
            }.bind()
    }
}

private object CirclePrompt {

    const val MemoryTitle: String = "Memory records"

    val System: MarkDown = run {
        val path = "/prompts/circle/prompt.md"
        CirclePrompt::class.java
            .getResourceAsStream(path)
            ?.bufferedReader()
            ?.use { reader -> reader.readText() }
            ?.let(::MarkDown)
            ?: error("Prompt resource not found: $path")
    }
}