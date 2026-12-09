package org.hnau.bagent.processor.circle.strategy

import ai.koog.agents.core.tools.SimpleTool
import ai.koog.serialization.typeToken
import org.hnau.bagent.i18n.FinishStrings
import org.hnau.commons.gen.pipe.annotations.Pipe

class FinishTool(
    dependencies: Dependencies,
) : SimpleTool<Unit>(
    argsType = typeToken<Unit>(),
    name = NAME,
    description = dependencies.finishStrings.toolDescription.text,
) {

    @Pipe
    interface Dependencies {

        val finishStrings: FinishStrings
    }

    companion object {

        const val NAME = "finish"

    }

    override suspend fun execute(
        args: Unit,
    ): String = error("Tool is handling by strategy")
}