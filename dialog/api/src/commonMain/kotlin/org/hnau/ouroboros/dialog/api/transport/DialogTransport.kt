package org.hnau.ouroboros.dialog.api.transport

import arrow.core.Either
import org.hnau.ouroboros.dialog.api.message.DialogMessage
import org.hnau.ouroboros.dialog.api.tool.DialogToolDescription

data class DialogError(
    val message: String,
)

class DialogTransport(
    val request: suspend (
        messages: List<DialogMessage>,
        tools: List<DialogToolDescription>,
    ) -> Either<DialogError, DialogMessage.Assistant>,
) {

    companion object
}
