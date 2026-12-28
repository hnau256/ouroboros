package org.hnau.ouroboros.processor.api.async

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.toMapper
import org.hnau.ouroboros.processor.api.tool.ToolId

@Serializable
data class AsyncLaunchInfo(
    val toolId: ToolId,
    val serializedArgument: JsonElement,
    val description: Description,
) {

    companion object {

        val jsonMapper: Mapper<String, AsyncLaunchInfo> =
            Json.toMapper(serializer())
    }
}
