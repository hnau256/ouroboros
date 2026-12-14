package org.hnau.bagent.processor.circle.async

import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.processor.async.AsyncRegistry
import org.hnau.bagent.processor.async.fold

internal fun AsyncRegistry.LaunchAndRemoveError.describe(
    strings: CircleAsyncProcessor.Strings,
): MarkDown = fold(
    ifToolNotFound = { id ->
        strings.toolNotFound(
            id,
        )
    },
    ifUnableParseArgument = { id, error ->
        strings.unableParseArgument(
            id,
            error,
        )
    },
)
