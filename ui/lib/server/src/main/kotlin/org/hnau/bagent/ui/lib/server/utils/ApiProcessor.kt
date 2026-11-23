package org.hnau.bagent.ui.lib.server.utils

import arrow.core.NonEmptyList
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.hnau.bagent.ui.lib.ApiJson
import org.hnau.bagent.ui.lib.ApiRequest
import org.hnau.bagent.ui.lib.catchingResult
import org.hnau.bagent.ui.lib.server.ApiHandler

internal fun interface ApiProcessor {

    suspend fun process(
        body: String,
    ): String
}

internal fun apiProcessor(
    handlers: NonEmptyList<ApiHandler<*>>,
    json: Json = ApiJson,
    onError: (Throwable) -> Unit = {},
): ApiProcessor {
    val handlersBySerialName = handlers.associateBy(ApiHandler<*>::handleSerialName)
    return ApiProcessor { body ->
        val request = catchingResult {
            json.decodeFromString(
                deserializer = ApiRequest.serializer(),
                string = body,
            )
        }.getOrElse { error ->
            onError(error)
            return@ApiProcessor errorResponse("Malformed request")
        }

        val handler = handlersBySerialName[request.type]
        if (handler == null) {
            onError(IllegalArgumentException("Unknown request type: ${request.type}"))
            return@ApiProcessor errorResponse("Unknown request type")
        }

        catchingResult {
            handler.process(
                element = request.value,
                json = json,
            )
        }.getOrElse { error ->
            onError(error)
            errorResponse("Internal error")
        }
    }
}

private fun errorResponse(
    message: String,
): String = buildJsonObject {
    put("error", message)
}.toString()
