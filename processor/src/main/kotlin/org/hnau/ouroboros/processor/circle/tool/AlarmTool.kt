package org.hnau.ouroboros.processor.circle.tool

import kotlinx.serialization.Serializable
import org.hnau.ouroboros.db.ToolId
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.async.AsyncToolInfo

data object AlarmTool {

    val id: ToolId = ToolId("alarm")

    @Serializable
    data class Argument(
        val timestamp: Timestamp,
    )

    fun create(): ToolInfo<Argument, String> = ToolInfo.create<Argument, String>(
        description = "Set an alarm for the given time. " +
                "When it fires, the result is delivered as a new event.",
    ) { argument ->
        val instant = argument.timestamp.instant
        instant.await()
        "Alarm fired at $instant."
    }

    fun createAsync(): AsyncToolInfo<Argument, String> = AsyncToolInfo(
        tool = create(),
        argumentSerializer = Argument.serializer(),
        argumentDescriber = { argument ->
            MarkDown("Alarm at ${argument.timestamp.instant}")
        },
        responseDescriber = ::MarkDown,
    )
}
