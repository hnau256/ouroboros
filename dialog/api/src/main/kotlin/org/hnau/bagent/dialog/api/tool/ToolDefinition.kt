package org.hnau.bagent.dialog.api.tool

import arrow.optics.Lens

data class ToolDefinition<A, C, I, S, E, O>(
    val tool: Tool<I, S, E, O>,
    val llm: LLMBinding<A, E, O>,
    val view: ToolView<A, S, E, O>,
    val serialization: ToolSerialization<S, E, O>,
    val buildInput: (arguments: A, context: StateAccess<C>) -> I,
)

fun <A, W, C, I, S, E, O> ToolDefinition<A, C, I, S, E, O>.mapContext(
    lens: Lens<W, C>,
): ToolDefinition<A, W, I, S, E, O> = ToolDefinition(
    tool = tool,
    llm = llm,
    view = view,
    serialization = serialization,
    buildInput = { arguments, context -> buildInput(arguments, context.map(lens)) },
)
