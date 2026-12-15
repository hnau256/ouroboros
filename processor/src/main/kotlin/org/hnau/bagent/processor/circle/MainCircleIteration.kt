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
import kotlin.time.Instant
import kotlin.uuid.Uuid

data object MainCircleIteration {

    @Pipe
    interface Dependencies {

        val strings: Strings

        val memory: Memory

        val asyncProcessor: AsyncProcessor

        val llmConnectionConfig: LLMConnectionConfig

        val mailbox: Mailbox

        fun circleMemory(
            strings: CircleMemory.Strings,
        ): CircleMemory.Dependencies

        fun circleStrategy(
            deferredChanges: DeferredChanges,
            strings: CircleStrategy.Strings,
        ): CircleStrategy.Dependencies
    }

    data class Strings(
        val prompt: PromptStrings = PromptStrings(),
        val memory: CircleMemory.Strings = CircleMemory.Strings(),
        val strategy: CircleStrategy.Strings = CircleStrategy.Strings(),
    )

    data class PromptStrings(
        val generalTitle: String = "General",
        val general: MarkDown = MarkDown(
            "You are BAgent, a personal assistant.\n" +
                    "Each run is short and isolated: you receive new events, act, update memory, and finish. " +
                    "Your context is discarded when you finish; the next run starts with no chat history " +
                    "and sees only the memory you leave behind.\n" +
                    "Do fast things now (messages, quick tools, memory edits). " +
                    "For anything that must happen later, schedule an async task and finish; " +
                    "its result will arrive later as a new memory event. " +
                    "Do not wait for long operations in the current run.\n" +
                    "The user sees only messages sent with send_message_to_user. " +
                    "Plain assistant text is internal and invisible. " +
                    "Send a message only when the user needs to know something; not every event requires a reply."
        ),
        val nowTitle: String = "Now",
        val now: (Instant) -> MarkDown = { instant ->
            MarkDown(
                "Current time: $instant (UTC). " +
                        "Use it as the reference for alarms and deadlines. " +
                        "All timestamps are ISO 8601 with timezone."
            )
        },
        val memoryTitle: String = "Memory records",
        val asyncTitle: String = "Active async tasks",
        val scheduledAsyncTitle: String = "Scheduled async tasks",
        val finishTitle: String = "Finish",
    )

    suspend fun launch(
        dependencies: Dependencies,
    ) {

        val initialMemoryState = dependencies
            .memory
            .awaitStateWithNewRecords()

        val memory = CircleMemory(
            initialRecords = initialMemoryState,
            dependencies = dependencies.circleMemory(
                strings = dependencies.strings.memory,
            ),
            updateMemory = dependencies.memory::updateOldAndMoveNewToOld,
        )

        val circleAsyncRegistry = dependencies
            .asyncProcessor
            .createCircleProcessor()

        val deferredChanges: DeferredChanges = CompositeDeferredChanges(
            parts = listOf(
                KeyValue(
                    key = dependencies.strings.prompt.memoryTitle,
                    value = memory.deferredChanges,
                ),
                KeyValue(
                    key = dependencies.strings.prompt.scheduledAsyncTitle,
                    value = circleAsyncRegistry,
                )
            )
        )

        val circleStrategy = CircleStrategy(
            dependencies = dependencies.circleStrategy(
                deferredChanges = deferredChanges,
                strings = dependencies.strings.strategy,
            ),
        )

        val circlePrompt = listOf(
            KeyValue(
                key = dependencies.strings.prompt.generalTitle,
                value = dependencies.strings.prompt.general,
            ),
            KeyValue(
                key = dependencies.strings.prompt.nowTitle,
                value = dependencies.strings.prompt.now(
                    Clock.System.now(),
                ),
            ),
            KeyValue(
                key = dependencies.strings.prompt.memoryTitle,
                value = memory.prompt,
            ),
            KeyValue(
                key = dependencies.strings.prompt.asyncTitle,
                value = circleAsyncRegistry.prompt,
            ),
            KeyValue(
                key = dependencies.strings.prompt.finishTitle,
                value = circleStrategy.prompt,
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
                .toolRegistry(tools)
                .functionalStrategy(circleStrategy)
                .build()
                .run(
                    agentInput = circlePrompt.text,
                    sessionId = Uuid.random().toString(),
                )
        }
    }
}
