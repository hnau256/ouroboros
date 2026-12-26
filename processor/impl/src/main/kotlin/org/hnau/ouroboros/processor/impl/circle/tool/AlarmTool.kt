package org.hnau.ouroboros.processor.impl.circle.tool

import kotlinx.serialization.Serializable
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.db.ToolId
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.impl.async.AsyncToolInfo
import kotlin.time.Instant

data object AlarmTool {

    internal val id: ToolId = ToolId("alarm")

    @Serializable
    data class Argument(
        internal val timestamp: Timestamp,
    )

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        internal val description: MarkDown = MarkDown(
            "Set an alarm for the given time. " +
                    "When it fires, the result is delivered as a new event.",
        ),
        internal val argumentDescription: (Argument) -> MarkDown = { argument ->
            MarkDown("Alarm at ${argument.timestamp.instant}")
        },
        internal val responseDescription: (Instant) -> MarkDown = { instant ->
            MarkDown("Alarm fired at $instant.")
        },
    )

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
            dependencies.strings.argumentDescription(argument)
        },
        responseDescriber = ::MarkDown,
    )
}
