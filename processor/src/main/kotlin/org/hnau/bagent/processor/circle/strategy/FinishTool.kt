package org.hnau.bagent.processor.circle.strategy

import org.hnau.bagent.db.ToolId
import org.hnau.bagent.processor.circle.tool.ToolInfo
import org.hnau.commons.gen.pipe.annotations.Pipe

data object FinishTool {

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        val toolDescription: String = "Finish the current circle. " +
                "If there are memory changes or async tasks that have not been reviewed yet, " +
                "returns a summary and requires a second finish call to confirm.",
    )

    fun createInfo(
        dependencies: Dependencies,
    ): ToolInfo<Unit, String> = ToolInfo.create<Unit, String>(
        description = dependencies.strings.toolDescription,
    ) {
        error("Tool is handling by strategy")
    }

    val id: ToolId =
        ToolId("finish")
}