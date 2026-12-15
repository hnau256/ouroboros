package org.hnau.bagent.processor.circle

import ai.koog.agents.core.tools.ToolRegistry
import org.hnau.bagent.db.ToolId
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.koog.withAIAgentBuilder
import org.hnau.bagent.processor.async.AsyncProcessor
import org.hnau.bagent.processor.changes.CompositeDeferredChanges
import org.hnau.bagent.processor.changes.DeferredChanges
import org.hnau.bagent.processor.circle.memory.CircleMemory
import org.hnau.bagent.processor.circle.strategy.CircleStrategy
import org.hnau.bagent.processor.circle.tool.ToolInfo
import org.hnau.bagent.processor.circle.tool.createTool
import org.hnau.bagent.processor.memory.Memory
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import kotlin.time.Clock
import kotlin.uuid.Uuid

data object MainCircleIteration {

    @Pipe
    interface Dependencies {

        val memory: Memory

        val asyncProcessor: AsyncProcessor

        val llmConnectionConfig: LLMConnectionConfig

        val mailbox: Mailbox

        fun circleMemory(): CircleMemory.Dependencies

        fun circleStrategy(
            deferredChanges: DeferredChanges,
        ): CircleStrategy.Dependencies
    }

    suspend fun launch(
        dependencies: Dependencies,
    ) {

        val initialMemoryState = dependencies
            .memory
            .awaitStateWithNewRecords()

        val memory = CircleMemory(
            initialRecords = initialMemoryState,
            dependencies = dependencies.circleMemory(),
            updateMemory = dependencies.memory::update,
        )

        val circleAsyncRegistry = dependencies
            .asyncProcessor
            .createCircleProcessor()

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

        dependencies.llmConnectionConfig.withAIAgentBuilder { aiAgentBuilder ->
            aiAgentBuilder
                .systemPrompt(CirclePrompt.System.text)
                .toolRegistry(tools)
                .functionalStrategy(circleStrategy)
                .build()
                .run(
                    agentInput = circleUserMessage.text,
                    sessionId = Uuid.random().toString(),
                )
        }
    }
}

private object CirclePrompt {

    private const val SystemResourcePath: String = "/prompts/circle/system.md"

    const val MemoryTitle: String = "Memory records"

    val System: MarkDown = MarkDown(
        CirclePrompt::class.java
            .getResourceAsStream(SystemResourcePath)
            ?.bufferedReader()
            ?.use { reader -> reader.readText() }
            ?: error("Prompt resource not found: $SystemResourcePath")
    )
}
