package org.hnau.bagent.processor.circle.async

import ai.koog.agents.core.tools.ToolRegistry
import arrow.core.getOrElse
import kotlinx.coroutines.CoroutineScope
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.memory.MemoryRecord
import org.hnau.bagent.dto.memory.MemoryUpdate
import org.hnau.bagent.processor.circle.joinToMarkDown
import org.hnau.bagent.processor.memory.Memory
import org.hnau.commons.gen.pipe.annotations.Pipe
import kotlin.collections.ifEmpty

class AsyncProcessor(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val memory: Memory

        val strings: Strings

        fun registry(): AsyncRegistry.Dependencies
    }

    data class Strings(
        val asyncCompleted: (description: AsyncDescription, result: AsyncResult) -> MarkDown = { description, result ->
            MarkDown(
                "Async task \"${description.markDown.text}\" completed with result:\n${result.markDown.text}"
            )
        },
        val asyncEmpty: MarkDown = MarkDown("No active async tasks."),
    )

    private val registry = AsyncRegistry(
        scope = scope,
        dependencies = dependencies.registry(),
        onAsyncCompleted = { description, result ->
            dependencies
                .memory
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

    val prompt: MarkDown
        get() = registry
            .active
            .value
            .map(AsyncDescription::markDown)
            .ifEmpty { listOf(dependencies.strings.asyncEmpty) }
            .joinToMarkDown()

    val tools: ToolRegistry = ToolRegistry {

    }
}