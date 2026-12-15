package org.hnau.bagent.processor.circle.strategy

import org.hnau.bagent.db.ToolId
import org.hnau.bagent.processor.circle.tool.ToolInfo

data object FinishTool {

    private const val ToolDescription: String = "Finish the current circle. " +
            "If there are memory changes or async tasks that have not been reviewed yet, " +
            "returns a summary and requires a second finish call to confirm."

    fun createInfo(): ToolInfo<Unit, String> = ToolInfo.create<Unit, String>(
        description = ToolDescription,
    ) {
        error("Tool is handling by strategy")
    }

    val id: ToolId =
        ToolId("finish")
}
