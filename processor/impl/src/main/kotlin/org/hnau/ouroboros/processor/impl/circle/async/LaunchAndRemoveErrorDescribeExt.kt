package org.hnau.ouroboros.processor.impl.circle.async

import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.impl.async.LaunchAndRemoveError
import org.hnau.ouroboros.processor.impl.async.fold

internal fun LaunchAndRemoveError.describe(): MarkDown = fold(
    ifToolNotFound = { toolId ->
        MarkDown("Tool \"${toolId.id}\" is not available, so the async task cannot be launched.")
    },
    ifUnableParseArgument = { toolId, error ->
        MarkDown(
            "Arguments of tool \"${toolId.id}\" cannot be parsed, so the async task cannot be launched: " +
                    "${error.message}"
        )
    },
)
