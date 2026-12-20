package org.hnau.ouroboros.processor.circle.tool

import ai.koog.agents.core.tools.annotations.LLMDescription
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.db.ToolId
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.dto.message.MessageToUser

data object SendMessageToUserTool {

    val id: ToolId = ToolId("send_message_to_user")

    @Serializable
    data class Argument(
        @LLMDescription("The message to send to the user. Supports markdown.")
        val message: String,
    )

    @Pipe
    interface Dependencies {

        val send: suspend (MessageToUser) -> Unit
    }

    fun create(
        dependencies: Dependencies,
    ): ToolInfo<Argument, Unit> = ToolInfo.create<Argument, Unit>(
        description = "Send a message to the user. " +
                "Use it to report results, ask questions and share progress. " +
                "Returns nothing.",
    ) { argument ->
        dependencies.send(
            MessageToUser(
                markDown = MarkDown(argument.message),
            )
        )
    }
}
