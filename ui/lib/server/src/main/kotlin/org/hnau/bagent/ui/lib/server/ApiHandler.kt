package org.hnau.bagent.ui.lib.server

import kotlinx.serialization.KSerializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.serializer
import org.hnau.bagent.ui.lib.ApiHandle
import org.hnau.bagent.ui.lib.ResultSerializer
import org.hnau.bagent.ui.lib.catchingResult

class ApiHandler<H : ApiHandle<*>> @PublishedApi internal constructor(
    @PublishedApi internal val handleSerializer: KSerializer<H>,
    @PublishedApi internal val block: suspend (H) -> Any?,
) {

    internal val handleSerialName: String
        get() = handleSerializer.descriptor.serialName

    internal suspend fun process(
        element: JsonElement,
        json: Json,
    ): String {
        val handle = json.decodeFromJsonElement(
            deserializer = handleSerializer,
            element = element,
        )
        @Suppress("UNCHECKED_CAST")
        return json.encodeToString(
            serializer = ResultSerializer(
                handle.responseSerializer as KSerializer<Any?>,
            ),
            value = catchingResult {
                block(handle)
            },
        )
    }
}

inline fun <reified H : ApiHandle<R>, R> apiHandler(
    noinline block: suspend (H) -> R,
): ApiHandler<H> = ApiHandler(
    handleSerializer = serializer<H>(),
    block = block,
)
