package org.hnau.ouroboros.processor.impl.circle.strategy

import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.impl.circle.tool.ToolInfo

internal data object ReviewChangesTool {

    fun create(
        describeChanges: () -> MarkDown?,
    ): ToolInfo<Unit, String> = ToolInfo.create<Unit, String>(
        description = "Show the memory changes and async task updates that will be applied " +
                "when the iteration finishes.",
    ) {
        describeChanges()
            ?.text
            ?: "No pending changes."
    }

    val id: ToolId =
        ToolId("review_changes")
}
