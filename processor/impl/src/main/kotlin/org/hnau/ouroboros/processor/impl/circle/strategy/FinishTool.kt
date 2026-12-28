package org.hnau.ouroboros.processor.impl.circle.strategy

import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.impl.circle.tool.ToolInfo

internal data object FinishTool {

    fun createInfo(): ToolInfo<Unit, String> = ToolInfo.create<Unit, String>(
        description = "Finish the current circle. " +
                "If there are memory changes or async tasks that have not been reviewed yet, " +
                "returns a summary and requires a second finish call to confirm.",
    ) {
        error("Tool is handling by strategy")
    }

    val id: ToolId =
        ToolId("finish")
}
