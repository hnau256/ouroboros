package org.hnau.bagent.processor.circle

import ai.koog.agents.core.tools.ToolRegistry
import org.hnau.bagent.i18n.CircleStrings
import org.hnau.bagent.i18n.MemoryStrings
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.koog.withAIAgentBuilder
import org.hnau.bagent.processor.changes.CompositeDeferredChanges
import org.hnau.bagent.processor.changes.DeferredChanges
import org.hnau.bagent.processor.circle.memory.CircleMemory
import org.hnau.bagent.processor.circle.strategy.CircleStrategy
import org.hnau.bagent.processor.memory.Memory
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import kotlin.uuid.Uuid

data object MainCircleIteration {

    @Pipe
    interface Dependencies {

        val circleStrings: CircleStrings

        val memory: Memory

        val llmConnectionConfig: LLMConnectionConfig

        fun circleMemory(
            memoryStrings: MemoryStrings,
        ): CircleMemory.Dependencies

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
            initialState = initialMemoryState,
            dependencies = dependencies.circleMemory(
                memoryStrings = dependencies.circleStrings.memory,
            ),
            updateMemory = dependencies.memory::update,
        )

        val deferredChanges: DeferredChanges = CompositeDeferredChanges(
            parts = listOf(
                KeyValue(
                    key = dependencies.circleStrings.prompt.memoryTitle,
                    value = memory.deferredChanges,
                )
            )
        )

        val circleStrategy = CircleStrategy(
            dependencies = dependencies.circleStrategy(
                deferredChanges = deferredChanges,
            ),
        )

        val circlePrompt = listOf(
            KeyValue(
                key = dependencies.circleStrings.prompt.generalTitle,
                value = dependencies.circleStrings.prompt.general,
            ),
            KeyValue(
                key = dependencies.circleStrings.prompt.memoryTitle,
                value = memory.prompt,
            ),
            KeyValue(
                key = dependencies.circleStrings.prompt.finishTitle,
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
