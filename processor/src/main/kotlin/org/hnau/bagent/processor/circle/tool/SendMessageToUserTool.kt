package org.hnau.bagent.processor.circle.tool

import ai.koog.agents.core.tools.annotations.LLMDescription
import kotlinx.serialization.Serializable
import org.hnau.bagent.db.ToolId
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.message.MessageToUser
import org.hnau.commons.gen.pipe.annotations.Pipe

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

        val strings: Strings
    }

    data class Strings(
        val description: String = "Send a message to the user. " +
                "Use it to report results, ask questions and share progress. " +
                "Returns nothing.",
    )

    fun create(
        dependencies: Dependencies,
    ): ToolInfo<Argument, Unit> = ToolInfo.create<Argument, Unit>(
        description = dependencies.strings.description,
    ) { argument ->
        dependencies.send(
            MessageToUser(
                markDown = MarkDown(argument.message),
            )
        )
    }
}
