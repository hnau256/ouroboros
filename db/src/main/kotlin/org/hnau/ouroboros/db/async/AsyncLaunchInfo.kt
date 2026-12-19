package org.hnau.ouroboros.db.async

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.hnau.ouroboros.db.Description
import org.hnau.ouroboros.db.ToolId
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.toMapper

@Serializable
data class AsyncLaunchInfo(
    val id: ToolId,
    val serializedArgument: JsonElement,
    val description: Description,
) {

    companion object {

        val jsonMapper: Mapper<String, AsyncLaunchInfo> =
            Json.toMapper(serializer())
    }
}