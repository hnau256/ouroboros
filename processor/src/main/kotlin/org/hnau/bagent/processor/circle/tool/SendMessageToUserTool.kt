package org.hnau.bagent.processor.circle.tool

import org.hnau.bagent.db.ToolId
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.message.MessageToUser
import org.hnau.commons.gen.pipe.annotations.Pipe

data object SendMessageToUserTool {

    val id: ToolId = ToolId("send_message_to_user")

    @Pipe
    interface Dependencies {

        val send: suspend (MessageToUser) -> Unit

        val strings: Strings
    }

    data class Strings(
        val description: String = "Send a message to the user. " +
                "Use it to report results, ask questions and share progress. " +
                "The message supports markdown.",
    )

    fun create(
        dependencies: Dependencies,
    ): ToolInfo<String, Unit> = ToolInfo.create<String, Unit>(
        description = dependencies.strings.description,
    ) { text ->
        dependencies.send(
            MessageToUser(
                markDown = MarkDown(text),
            )
        )
    }
}
