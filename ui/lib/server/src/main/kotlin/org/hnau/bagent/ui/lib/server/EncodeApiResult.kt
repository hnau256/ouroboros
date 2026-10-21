package org.hnau.bagent.ui.lib.server

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import org.hnau.bagent.ui.lib.ResultSerializer

internal suspend fun <O> encodeApiResult(
    json: Json,
    serializer: KSerializer<O>,
    execute: suspend () -> O,
): String {
    val result: Result<O> = try {
        Result.success(execute())
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Throwable) {
        Result.failure(exception)
    }

    return json.encodeToString(
        serializer = ResultSerializer(serializer),
        value = result,
    )
}
