package org.hnau.ouroboros.processor.impl.async

import arrow.core.Either
import arrow.core.raise.either
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.hnau.ouroboros.dto.markdown.MarkDown

internal fun <I, O> AsyncToolInfo<I, O>.decodeArgument(
    serializedArgument: JsonElement,
): Either<Throwable, I> = either {
    try {
        Json.decodeFromJsonElement(
            deserializer = argumentSerializer,
            element = serializedArgument,
        )
    } catch (error: Throwable) {
        raise(error)
    }
}

internal fun <I, O> AsyncToolInfo<I, O>.describeArgument(
    serializedArgument: JsonElement,
): Either<Throwable, MarkDown> = decodeArgument(serializedArgument)
    .map(argumentDescriber)
