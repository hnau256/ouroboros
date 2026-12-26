package org.hnau.ouroboros.processor.async

import kotlinx.coroutines.CoroutineScope
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.ouroboros.db.ToolId
import org.hnau.ouroboros.dto.memory.MemoryRecord
import org.hnau.ouroboros.processor.circle.async.CircleAsyncProcessor
import org.hnau.ouroboros.processor.memory.Memory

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
        onAsyncToolCompleted = { launchInfo, argumentDescription, resultDescription ->
            dependencies
                .memory
                .addNewRecord(
                    MemoryRecord(
                        content = "Async task \"${launchInfo.description.markDown.text}\" " +
                                "(tool: ${launchInfo.id.id}, arguments: ${argumentDescription.text}) " +
                                "completed with result:\n${resultDescription.text}",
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
