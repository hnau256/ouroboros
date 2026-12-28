package org.hnau.ouroboros.processor.impl.circle.tool

import kotlinx.serialization.Serializable
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.api.circle.AlarmToolStrings
import org.hnau.ouroboros.processor.impl.async.AsyncToolInfo

internal data object AlarmTool {

    internal val id: ToolId = ToolId("alarm")

    @Serializable
    internal data class Argument(
        internal val timestamp: Timestamp,
    )

    @Pipe
    internal interface Dependencies {

        val strings: AlarmToolStrings
    }

    internal fun create(
        dependencies: Dependencies,
    ): ToolInfo<Argument, String> = ToolInfo.create<Argument, String>(
        description = dependencies.strings.description.text,
    ) { argument ->
        val instant = argument.timestamp.instant
        instant.await()
        dependencies.strings.responseDescription(instant).text
    }

    internal fun createAsync(
        dependencies: Dependencies,
    ): AsyncToolInfo<Argument, String> = AsyncToolInfo(
        tool = create(
            dependencies = dependencies,
        ),
        argumentSerializer = Argument.serializer(),
        argumentDescriber = { argument ->
            dependencies.strings.argumentDescription(argument.timestamp.instant)
        },
        responseDescriber = ::MarkDown,
    )
}
