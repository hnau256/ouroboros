package org.hnau.bagent.processor.async

import arrow.core.getOrElse
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.json.JsonElement
import org.hnau.bagent.db.Description
import org.hnau.bagent.db.ToolId
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.memory.MemoryRecord
import org.hnau.bagent.dto.memory.MemoryUpdate
import org.hnau.bagent.processor.circle.async.CircleAsyncProcessor
import org.hnau.bagent.processor.memory.Memory
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue

class AsyncProcessor(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
    private val asyncToolInfos: List<KeyValue<ToolId, AsyncToolInfo<*, *>>>,
) {

    @Pipe
    interface Dependencies {

        val memory: Memory

        val strings: Strings

        fun registry(): AsyncRegistry.Dependencies

        fun circleAsyncRegistry(
            registry: AsyncRegistry,
            strings: CircleAsyncProcessor.Strings,
        ): CircleAsyncProcessor.Dependencies
    }

    data class Strings(
        val asyncCompleted: (
            id: ToolId,
            description: Description,
            serializedArgument: JsonElement,
            result: MarkDown,
        ) -> MarkDown = { id, description, serializedArgument, result ->
            MarkDown(
                "Async task \"${description.markDown.text}\" " +
                        "(tool: ${id.id}, arguments: $serializedArgument) " +
                        "completed with result:\n${result.text}"
            )
        },
        val circleAsyncProcessor: CircleAsyncProcessor.Strings = CircleAsyncProcessor.Strings(),
    )

    private val registry = AsyncRegistry(
        scope = scope,
        dependencies = dependencies.registry(),
        asyncToolInfos = asyncToolInfos,
        onAsyncToolCompleted = { launchInfo, result ->
            dependencies
                .memory
                .update(
                    updates = listOf(
                        MemoryUpdate.Add(
                            content = MemoryRecord(
                                content = dependencies
                                    .strings
                                    .asyncCompleted(
                                        launchInfo.id,
                                        launchInfo.description,
                                        launchInfo.serializedArgument,
                                        result,
                                    )
                                    .text,
                            ),
                        ),
                    ),
                    readUpTo = null,
                )
                .getOrElse { memoryError ->
                    error("Failed to add async result to memory: $memoryError")
                }
        },
    )

    fun createCircleProcessor(): CircleAsyncProcessor = CircleAsyncProcessor(
        asyncToolInfos = asyncToolInfos,
        dependencies = dependencies.circleAsyncRegistry(
            registry = registry,
            strings = dependencies.strings.circleAsyncProcessor,
        )
    )
}
