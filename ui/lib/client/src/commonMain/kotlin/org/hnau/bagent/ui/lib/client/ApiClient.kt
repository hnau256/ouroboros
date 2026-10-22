package org.hnau.bagent.ui.lib.client

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.content.TextContent
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.serializer
import org.hnau.bagent.ui.lib.ApiHandle
import org.hnau.bagent.ui.lib.ApiJson
import org.hnau.bagent.ui.lib.ApiRoute
import org.hnau.bagent.ui.lib.ApiTypeField
import org.hnau.bagent.ui.lib.ResultSerializer

class ApiClient(
    @PublishedApi
    internal val httpClient: HttpClient,
    baseUrl: String,
) {

    @PublishedApi
    internal val url: String = baseUrl.trimEnd('/') + ApiRoute

    suspend inline fun <R, reified H : ApiHandle<R>> call(
        handle: H,
    ): Result<R> = catching {
        val handleSerializer = serializer<H>()
        val fields = ApiJson
            .encodeToJsonElement(
                serializer = handleSerializer,
                value = handle,
            )
            .jsonObject

        val body = buildJsonObject {
            put(ApiTypeField, handleSerializer.descriptor.serialName)
            fields.forEach { (key, element) ->
                put(key, element)
            }
        }.toString()

        val responseText = httpClient
            .post(url) {
                setBody(
                    TextContent(
                        text = body,
                        contentType = ContentType.Application.Json,
                    )
                )
            }
            .body<String>()

        ApiJson
            .decodeFromString(
                deserializer = ResultSerializer(handle.responseSerializer),
                string = responseText,
            )
            .getOrThrow()
    }
}

@PublishedApi
internal inline fun <T> catching(
    block: () -> T,
): Result<T> = try {
    Result.success(block())
} catch (exception: CancellationException) {
    throw exception
} catch (exception: Throwable) {
    Result.failure(exception)
}
