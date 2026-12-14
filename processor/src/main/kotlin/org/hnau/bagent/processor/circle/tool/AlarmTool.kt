package org.hnau.bagent.processor.circle.tool

import ai.koog.agents.core.tools.annotations.LLMDescription
import kotlinx.serialization.Serializable
import org.hnau.bagent.db.ToolId
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.processor.async.AsyncToolInfo
import org.hnau.commons.gen.pipe.annotations.Pipe
import kotlin.time.Instant

data object AlarmTool {

    val id: ToolId = ToolId("alarm")

    @Serializable
    data class Argument(
        val timestamp: Timestamp,
    )

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        val description: String = "Set an alarm for the given time. " +
                "When it fires, the result is delivered as a new event.",
        val result: (Instant) -> MarkDown = { instant ->
            MarkDown("Alarm fired at $instant.")
        },
    )

    fun create(
        dependencies: Dependencies,
    ): ToolInfo<Argument, String> = ToolInfo.create<Argument, String>(
        description = dependencies.strings.description,
    ) { argument ->
        val instant = argument.timestamp.instant
        instant.await()
        dependencies.strings.result(instant).text
    }

    fun createAsync(
        dependencies: Dependencies,
    ): AsyncToolInfo<Argument, String> = AsyncToolInfo(
        tool = create(
            dependencies = dependencies,
        ),
        argumentSerializer = Argument.serializer(),
        responseDescriber = ::MarkDown,
    )
}
