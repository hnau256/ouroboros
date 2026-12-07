package org.hnau.bagent.dialog.api.tool

data class ToolDefinition<A, I, S, E, O>(
    val tool: Tool<I, S, E, O>,
    val llm: LLMBinding<A, E, O>,
    val view: ToolView<A, S, E, O>,
    val serialization: ToolSerialization<S, E, O>,
    val buildInput: (arguments: A) -> I,
)
