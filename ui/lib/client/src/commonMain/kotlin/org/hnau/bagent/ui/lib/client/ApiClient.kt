package org.hnau.bagent.ui.lib.client

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.content.TextContent
import kotlinx.serialization.serializer
import org.hnau.bagent.ui.lib.ApiHandle
import org.hnau.bagent.ui.lib.ApiJson
import org.hnau.bagent.ui.lib.ApiRequest
import org.hnau.bagent.ui.lib.ApiRoute
import org.hnau.bagent.ui.lib.catchingResult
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
    ): Result<R> = catchingResult {
        val handleSerializer = serializer<H>()
        val body = ApiJson.encodeToString(
            serializer = ApiRequest.serializer(),
            value = ApiRequest(
                type = handleSerializer.descriptor.serialName,
                value = ApiJson.encodeToJsonElement(
                    serializer = handleSerializer,
                    value = handle,
                ),
            ),
        )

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
