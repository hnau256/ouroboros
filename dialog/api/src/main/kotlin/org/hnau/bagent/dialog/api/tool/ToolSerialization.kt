package org.hnau.bagent.dialog.api.tool

import kotlinx.serialization.KSerializer

data class ToolSerialization<S, E, O>(
    val state: KSerializer<S>,
    val error: KSerializer<E>,
    val result: KSerializer<O>,
) {

    companion object
}
