package org.hnau.ouroboros.processor.impl.async

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.ouroboros.processor.api.async.AsyncInfo
import org.hnau.ouroboros.processor.api.async.AsyncLaunchId
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.api.memory.MemoryRecord
import org.hnau.ouroboros.processor.impl.circle.async.CircleAsyncProcessor
import org.hnau.ouroboros.processor.impl.memory.MemoryImpl

internal class AsyncProcessor internal constructor(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
    private val asyncToolInfos: List<KeyValue<ToolId, AsyncToolInfo<*, *>>>,
) {

    @Pipe
    internal interface Dependencies {

        val memory: MemoryImpl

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
                                "(tool: ${launchInfo.toolId.id}, arguments: ${argumentDescription.text}) " +
                                "completed with result:\n${resultDescription.text}",
                    )
                )
        },
    )

    internal val active: StateFlow<Map<AsyncLaunchId, AsyncInfo>>
        get() = registry.active

    internal fun createCircleProcessor(): CircleAsyncProcessor = CircleAsyncProcessor(
        asyncToolInfos = asyncToolInfos,
        dependencies = dependencies.circleAsyncRegistry(
            registry = registry,
        )
    )
}
