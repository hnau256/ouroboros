package org.hnau.bagent.ui.lib.server

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import org.hnau.bagent.ui.lib.ApiHandle
import org.hnau.bagent.ui.lib.ApiJson

internal fun interface ApiProcessor {

    suspend fun process(
        body: String,
    ): String
}

internal fun <H : ApiHandle<*>> apiProcessor(
    handleSerializer: KSerializer<H>,
    respond: suspend (H) -> String,
    json: Json = ApiJson,
): ApiProcessor = ApiProcessor { body ->
    respond(
        json.decodeFromString(
            deserializer = handleSerializer,
            string = body,
        )
    )
}
