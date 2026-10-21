package org.hnau.bagent.ui.lib.server

import kotlinx.serialization.json.Json
import org.hnau.bagent.ui.lib.ApiHandle
import org.hnau.bagent.ui.lib.ApiJson

suspend fun <O> ApiHandle<O>.respond(
    json: Json = ApiJson,
    execute: suspend () -> O,
): String = encodeApiResult(
    json = json,
    serializer = responseSerializer,
    execute = execute,
)
