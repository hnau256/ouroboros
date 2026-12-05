package org.hnau.bagent.dialog.api.tool

data class DialogTool<D, I, S, O>(
    val tool: Tool<I, S, O>,
    val updateDialogState: ((D, O) -> D)? = null,
)
