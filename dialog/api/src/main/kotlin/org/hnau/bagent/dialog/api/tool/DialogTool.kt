package org.hnau.bagent.dialog.api.tool

data class DialogTool<D, I, S, E, O>(
    val tool: Tool<I, S, E, O>,
    val updateDialogState: ((D, O) -> D)? = null,
)
