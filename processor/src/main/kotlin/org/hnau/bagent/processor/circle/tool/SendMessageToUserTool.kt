package org.hnau.bagent.processor.circle.tool

import ai.koog.agents.core.tools.annotations.LLMDescription
import kotlinx.serialization.Serializable
import org.hnau.bagent.db.ToolId
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.message.MessageToUser
import org.hnau.commons.gen.pipe.annotations.Pipe

data object SendMessageToUserTool {

    private const val Description: String = "Send a message to the user. " +
            "Use it to report results, ask questions and share progress. " +
            "Returns nothing."
    private const val MessageDescription: String = "The message to send to the user. Supports markdown."

    val id: ToolId = ToolId("send_message_to_user")

    @Serializable
    data class Argument(
        @LLMDescription(MessageDescription)
        val message: String,
    )

    @Pipe
    interface Dependencies {

        val send: suspend (MessageToUser) -> Unit
    }

    fun create(
        dependencies: Dependencies,
    ): ToolInfo<Argument, Unit> = ToolInfo.create<Argument, Unit>(
        description = Description,
    ) { argument ->
        dependencies.send(
            MessageToUser(
                markDown = MarkDown(argument.message),
            )
        )
    }
}
