package org.hnau.ouroboros.processor.circle

import ai.koog.agents.core.tools.ToolRegistry
import org.hnau.ouroboros.db.ToolId
import org.hnau.ouroboros.dto.llm.LLMConnectionConfig
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.dto.memory.MemoryRecord
import org.hnau.ouroboros.dto.memory.MemoryRecordAgeValues
import org.hnau.ouroboros.koog.withAIAgentBuilder
import org.hnau.ouroboros.processor.async.AsyncProcessor
import org.hnau.ouroboros.processor.changes.CompositeDeferredChanges
import org.hnau.ouroboros.processor.changes.DeferredChanges
import org.hnau.ouroboros.processor.circle.memory.CircleMemory
import org.hnau.ouroboros.processor.circle.strategy.CircleStrategy
import org.hnau.ouroboros.processor.circle.tool.ToolInfo
import org.hnau.ouroboros.processor.circle.tool.createTool
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import kotlin.time.Clock
import kotlin.uuid.Uuid

data object MainCircleIteration {

    @Pipe
    interface Dependencies {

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
        initialMemoryState: MemoryRecordAgeValues<List<MemoryRecord>>,
        updateMemory: suspend (
            recordsToRemove: List<MemoryRecord>,
            recordsToAddAsOld: List<MemoryRecord>,
        ) -> Unit,
    ) {

        val memory = CircleMemory(
            initialRecords = initialMemoryState,
            dependencies = dependencies.circleMemory(),
            updateMemory = updateMemory,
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
