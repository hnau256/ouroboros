package org.hnau.bagent.ui.lib.server

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import org.hnau.bagent.ui.lib.ApiHandle
import org.hnau.bagent.ui.lib.ApiJson
import org.hnau.bagent.ui.lib.ResultSerializer

internal fun interface ApiProcessor {

    suspend fun process(
        body: String,
    ): String
}

internal fun <H : ApiHandle<*>> apiProcessor(
    handleSerializer: KSerializer<H>,
    respond: suspend (H) -> Any?,
    json: Json = ApiJson,
): ApiProcessor = ApiProcessor { body ->
    val handle = json.decodeFromString(
        deserializer = handleSerializer,
        string = body,
    )

    val result: Result<Any?> = try {
        Result.success(respond(handle))
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Throwable) {
        Result.failure(exception)
    }

    @Suppress("UNCHECKED_CAST")
    json.encodeToString(
        serializer = ResultSerializer(
            handle.responseSerializer as KSerializer<Any?>,
        ),
        value = result,
    )
}
