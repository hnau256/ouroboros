package org.hnau.bagent.ui.client

import io.ktor.client.HttpClient
import org.hnau.bagent.ui.common.BAgentApiHandle
import org.hnau.bagent.ui.lib.client.ApiClient

fun bAgentApiClient(
    httpClient: HttpClient,
    baseUrl: String,
): ApiClient = ApiClient(
    httpClient = httpClient,
    baseUrl = baseUrl,
    handleSerializer = BAgentApiHandle.serializer,
)
