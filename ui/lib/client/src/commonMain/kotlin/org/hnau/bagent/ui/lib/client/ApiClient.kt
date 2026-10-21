package org.hnau.bagent.ui.lib.client

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.content.TextContent
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import org.hnau.bagent.ui.lib.ApiHandle
import org.hnau.bagent.ui.lib.ApiJson
import org.hnau.bagent.ui.lib.ApiRoute
import org.hnau.bagent.ui.lib.ResultSerializer

class ApiClient(
    private val httpClient: HttpClient,
    baseUrl: String,
    private val handleSerializer: KSerializer<*>,
    private val json: Json = ApiJson,
) {

    private val url: String = baseUrl.trimEnd('/') + ApiRoute

    @Suppress("UNCHECKED_CAST")
    private val encodeSerializer: KSerializer<ApiHandle<*>> =
        handleSerializer as KSerializer<ApiHandle<*>>

    suspend fun <R> call(
        handle: ApiHandle<R>,
    ): Result<R> = catching {
        val body = json.encodeToString(
            serializer = encodeSerializer,
            value = handle,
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

        json
            .decodeFromString(
                deserializer = ResultSerializer(handle.responseSerializer),
                string = responseText,
            )
            .getOrThrow()
    }
}

private inline fun <T> catching(
    block: () -> T,
): Result<T> = try {
    Result.success(block())
} catch (exception: CancellationException) {
    throw exception
} catch (exception: Throwable) {
    Result.failure(exception)
}
