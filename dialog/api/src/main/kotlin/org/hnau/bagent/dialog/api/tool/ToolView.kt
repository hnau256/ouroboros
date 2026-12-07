package org.hnau.bagent.dialog.api.tool

import org.hnau.bagent.dto.markdown.MarkDown

data class ToolView<A, S, E, O>(
    val describeArguments: (A) -> MarkDown,
    val describeState: (S) -> MarkDown,
    val describeResult: (O) -> MarkDown,
    val describeError: (E) -> MarkDown,
) {

    companion object
}
