package org.hnau.bagent.processor.circle

import arrow.core.getOrElse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.hnau.bagent.db.settings.Settings
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.memory.MemoryRecord
import org.hnau.bagent.dto.memory.MemoryUpdate
import org.hnau.bagent.processor.circle.async.AsyncDescription
import org.hnau.bagent.processor.circle.async.AsyncRegistry
import org.hnau.bagent.processor.circle.async.AsyncResult
import org.hnau.bagent.processor.memory.Memory
import org.hnau.commons.gen.pipe.annotations.Pipe

data object MainCircle {

    @Pipe
    interface Dependencies {

        val settings: Settings

        val circleConfig: CircleConfig

        val strings: Strings

        fun memory(): Memory.Dependencies

        fun circle(
            memory: Memory,
            asyncRegistry: AsyncRegistry,
            llmConnectionConfig: LLMConnectionConfig,
            strings: MainCircleIteration.Strings,
        ): MainCircleIteration.Dependencies

        fun asyncRegistry(): AsyncRegistry.Dependencies
    }

    data class Strings(
        val circle: MainCircleIteration.Strings = MainCircleIteration.Strings(),
        val asyncCompleted: (description: AsyncDescription, result: AsyncResult) -> MarkDown = { description, result ->
            MarkDown(
                "Async task \"${description.markDown.text}\" completed with result:\n${result.markDown.text}"
            )
        },
    )

    fun launch(
        scope: CoroutineScope,
        dependencies: Dependencies,
    ) {

        val memory = Memory(
            dependencies = dependencies.memory(),
        )

        val asyncRegistry = AsyncRegistry(
            scope = scope,
            dependencies = dependencies.asyncRegistry(),
            onAsyncCompleted = { description, result ->
                memory
                    .update(
                        updates = listOf(
                            MemoryUpdate.Add(
                                content = MemoryRecord(
                                    content = dependencies
                                        .strings
                                        .asyncCompleted(description, result)
                                        .text,
                                )
                            )
                        ),
                        readUpTo = null,
                    )
                    .getOrElse { memoryError ->
                        error("Failed to add async result to memory: $memoryError")
                    }
            }
        )

        scope.launch {

            while (true) {

                val llmConnectionConfig = dependencies
                    .settings
                    .llmConfig
                    .value
                    .filterNotNull()
                    .first()

                MainCircleIteration.launch(
                    dependencies = dependencies.circle(
                        memory = memory,
                        asyncRegistry = asyncRegistry,
                        llmConnectionConfig = llmConnectionConfig,
                        strings = dependencies.strings.circle,
                    )
                )
            }
        }
    }
}
