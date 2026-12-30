package org.hnau.ouroboros.dialog.api.transport

import org.hnau.ouroboros.dialog.api.message.DialogMessage
import org.hnau.ouroboros.dialog.api.tool.DialogToolDescription

class DialogTransport(
    val request: suspend (
        messages: List<DialogMessage>,
        tools: List<DialogToolDescription>,
    ) -> Result<DialogMessage.Assistant>,
) {

    companion object
}
