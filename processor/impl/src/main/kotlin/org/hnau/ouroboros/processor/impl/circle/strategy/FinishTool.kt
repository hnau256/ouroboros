package org.hnau.ouroboros.processor.impl.circle.strategy

import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.impl.circle.tool.ToolInfo

internal data object FinishTool {

    fun createInfo(): ToolInfo<Unit, String> = ToolInfo.create<Unit, String>(
        description = "Finish the current circle and apply all staged memory changes " +
                "and async task updates.",
    ) {
        error("Tool is handling by strategy")
    }

    val id: ToolId =
        ToolId("finish")
}
