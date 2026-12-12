package org.hnau.bagent.processor.circle

import ai.koog.agents.core.tools.ToolRegistry
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.koog.withAIAgentBuilder
import org.hnau.bagent.processor.changes.CompositeDeferredChanges
import org.hnau.bagent.processor.changes.DeferredChanges
import org.hnau.bagent.processor.circle.async.AsyncDescription
import org.hnau.bagent.processor.circle.async.AsyncRegistry
import org.hnau.bagent.processor.circle.memory.CircleMemory
import org.hnau.bagent.processor.circle.strategy.CircleStrategy
import org.hnau.bagent.processor.memory.Memory
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import kotlin.uuid.Uuid

data object MainCircleIteration {

    @Pipe
    interface Dependencies {

        val strings: Strings

        val memory: Memory

        val asyncRegistry: AsyncRegistry

        val llmConnectionConfig: LLMConnectionConfig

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
            "You are BAgent, a personal assistant. " +
                    "Process the new events."
        ),
        val memoryTitle: String = "Memory records",
        val asyncTitle: String = "Active async tasks",
        val asyncEmpty: MarkDown = MarkDown("No active async tasks."),
        val finishTitle: String = "Finish",
    )

    suspend fun launch(
        dependencies: Dependencies,
    ) {

        val initialMemoryState = dependencies
            .memory
            .awaitStateWithNewRecords()

        val memory = CircleMemory(
            initialState = initialMemoryState,
            dependencies = dependencies.circleMemory(
                strings = dependencies.strings.memory,
            ),
            updateMemory = dependencies.memory::update,
        )

        val deferredChanges: DeferredChanges = CompositeDeferredChanges(
            parts = listOf(
                KeyValue(
                    key = dependencies.strings.prompt.memoryTitle,
                    value = memory.deferredChanges,
                )
            )
        )

        val circleStrategy = CircleStrategy(
            dependencies = dependencies.circleStrategy(
                deferredChanges = deferredChanges,
                strings = dependencies.strings.strategy,
            ),
        )

        val activeAsyncsPrompt = dependencies
            .asyncRegistry
            .active
            .value
            .map(AsyncDescription::markDown)
            .ifEmpty { listOf(dependencies.strings.prompt.asyncEmpty) }
            .joinToMarkDown()

        val circlePrompt = listOf(
            KeyValue(
                key = dependencies.strings.prompt.generalTitle,
                value = dependencies.strings.prompt.general,
            ),
            KeyValue(
                key = dependencies.strings.prompt.memoryTitle,
                value = memory.prompt,
            ),
            KeyValue(
                key = dependencies.strings.prompt.asyncTitle,
                value = activeAsyncsPrompt,
            ),
            KeyValue(
                key = dependencies.strings.prompt.finishTitle,
                value = circleStrategy.prompt,
            ),
        ).toPrompt()

        val tools = listOf(
            memory.tools,
            circleStrategy.tools,
        ).fold(
            initial = ToolRegistry.EMPTY,
            operation = ToolRegistry::plus,
        )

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
