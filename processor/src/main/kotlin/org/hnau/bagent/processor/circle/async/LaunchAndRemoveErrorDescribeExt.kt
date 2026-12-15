package org.hnau.bagent.processor.circle.async

import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.processor.async.AsyncRegistry
import org.hnau.bagent.processor.async.fold

internal fun AsyncRegistry.LaunchAndRemoveError.describe(): MarkDown = fold(
    ifToolNotFound = { id ->
        MarkDown("Tool \"${id.id}\" is not available, so the async task cannot be launched.")
    },
    ifUnableParseArgument = { id, error ->
        MarkDown(
            "Arguments of tool \"${id.id}\" cannot be parsed, so the async task cannot be launched: " +
                    "${error.message}"
        )
    },
)
