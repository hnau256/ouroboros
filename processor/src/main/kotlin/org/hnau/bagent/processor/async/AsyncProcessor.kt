package org.hnau.bagent.processor.async

import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.json.JsonElement
import org.hnau.bagent.db.Description
import org.hnau.bagent.db.ToolId
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.memory.MemoryRecord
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

        fun registry(): AsyncRegistry.Dependencies

        fun circleAsyncRegistry(
            registry: AsyncRegistry,
        ): CircleAsyncProcessor.Dependencies
    }

    private val registry = AsyncRegistry(
        scope = scope,
        dependencies = dependencies.registry(),
        asyncToolInfos = asyncToolInfos,
        onAsyncToolCompleted = { launchInfo, result ->
            dependencies
                .memory
                .addNewRecord(
                    MemoryRecord(
                        content = asyncCompleted(
                            id = launchInfo.id,
                            description = launchInfo.description,
                            serializedArgument = launchInfo.serializedArgument,
                            result = result,
                        ).text,
                    )
                )
        },
    )

    fun createCircleProcessor(): CircleAsyncProcessor = CircleAsyncProcessor(
        asyncToolInfos = asyncToolInfos,
        dependencies = dependencies.circleAsyncRegistry(
            registry = registry,
        )
    )
}

private fun asyncCompleted(
    id: ToolId,
    description: Description,
    serializedArgument: JsonElement,
    result: MarkDown,
): MarkDown = MarkDown(
    "Async task \"${description.markDown.text}\" " +
            "(tool: ${id.id}, arguments: $serializedArgument) " +
            "completed with result:\n${result.text}"
)
