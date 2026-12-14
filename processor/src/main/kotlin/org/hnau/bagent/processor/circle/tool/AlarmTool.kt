package org.hnau.bagent.processor.circle.tool

import kotlinx.serialization.builtins.serializer
import org.hnau.bagent.db.ToolId
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.processor.async.AsyncToolInfo
import org.hnau.commons.gen.pipe.annotations.Pipe
import kotlin.time.Instant

data object AlarmTool {


    val id: ToolId = ToolId("alarm")

    @Pipe
    interface Dependencies {

        val iso8601Description: ISO8601Description

        val strings: Strings
    }

    data class Strings(
        val description: (ISO8601Description) -> String = { iso8601Description ->
            "Set an alarm that fires at the given time and returns after it. " +
                    "The time is ${iso8601Description.description.text}."
        },
        val result: (Instant) -> MarkDown = { instant ->
            MarkDown("Alarm fired at $instant.")
        },
    )

    fun create(
        dependencies: Dependencies,
    ): ToolInfo<Instant, String> = ToolInfo.create<Instant, String>(
        description = dependencies.strings.description(
            dependencies.iso8601Description,
        ),
    ) { instant ->
        instant.await()
        dependencies.strings.result(instant).text
    }


    fun createAsync(
        dependencies: Dependencies,
    ): AsyncToolInfo<Instant, String> = AsyncToolInfo(
        tool = create(
            dependencies = dependencies,
        ),
        argumentSerializer = Instant.serializer(),
        responseDescriber = ::MarkDown,
    )
}