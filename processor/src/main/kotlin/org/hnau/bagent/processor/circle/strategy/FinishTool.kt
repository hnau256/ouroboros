package org.hnau.bagent.processor.circle.strategy

import ai.koog.agents.core.tools.SimpleTool
import ai.koog.serialization.typeToken
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.commons.gen.pipe.annotations.Pipe

class FinishTool(
    dependencies: Dependencies,
) : SimpleTool<Unit>(
    argsType = typeToken<Unit>(),
    name = NAME,
    description = dependencies.strings.toolDescription.text,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        val toolDescription: MarkDown = MarkDown(
            "Finish the current circle. " +
                    "If there are memory changes that have not been reviewed yet, " +
                    "returns a summary and requires a second finish call to confirm."
        ),
    )

    companion object {

        const val NAME = "finish"

    }

    override suspend fun execute(
        args: Unit,
    ): String = error("Tool is handling by strategy")
}
