package org.hnau.bagent.processor.circle.tool

import kotlinx.serialization.Serializable
import org.hnau.bagent.db.ToolId
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.processor.async.AsyncToolInfo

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
        responseDescriber = ::MarkDown,
    )
}
