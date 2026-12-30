package org.hnau.ouroboros.dialog.api.tool

import kotlinx.serialization.KSerializer
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.ouroboros.dialog.api.DialogToolId

data class DialogToolDescription(
    val id: DialogToolId,
    val description: String,
    val argumentsSerializer: KSerializer<*>,
)

data class StateToolResult<D, R>(
    val newState: D,
    val output: R,
)

data class DialogTool<D, A, R>(
    val id: DialogToolId,
    val description: String,
    val argumentsSerializer: KSerializer<A>,
    val resultSerializer: KSerializer<R>,
    val execution: DialogToolExecution<D, A, R>,
)

@Fold
sealed interface DialogToolExecution<D, A, R> {

    data class Stateless<D, A, R>(
        val execute: suspend (arguments: A) -> Result<R>,
    ) : DialogToolExecution<D, A, R>

    data class StateBased<D, A, R>(
        val execute: suspend (
            state: D,
            arguments: A,
        ) -> Result<StateToolResult<D, R>>,
    ) : DialogToolExecution<D, A, R>
}
