package org.hnau.ouroboros.processor.impl.circle.tool

import ai.koog.agents.core.tools.Tool
import ai.koog.serialization.TypeToken
import ai.koog.serialization.typeToken
import org.hnau.ouroboros.processor.api.tool.ToolId


internal fun <I, O> ToolInfo<I, O>.createTool(
    id: ToolId,
): Tool<I, O> = object : Tool<I, O>(
    argsType = inType,
    resultType = outType,
    name = id.id,
    description = description,
) {

    override suspend fun execute(
        args: I,
    ): O = execute.invoke(
        args,
    )
}

internal class ToolInfo<in I, out O>(
    val inType: TypeToken,
    val outType: TypeToken,
    val description: String,
    val execute: suspend (I) -> O,
) {

    companion object {

        inline fun <reified I, reified O> create(
            description: String,
            noinline execute: suspend (I) -> O,
        ): ToolInfo<I, O> = ToolInfo(
            inType = typeToken<I>(),
            outType = typeToken<O>(),
            description = description,
            execute = execute,
        )
    }
}