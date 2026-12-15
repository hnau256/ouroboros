package org.hnau.bagent.processor.async

import kotlinx.coroutines.CoroutineScope
import org.hnau.bagent.db.ToolId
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
                        content = "Async task \"${launchInfo.description.markDown.text}\" " +
                                "(tool: ${launchInfo.id.id}, arguments: ${launchInfo.serializedArgument}) " +
                                "completed with result:\n${result.text}",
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
