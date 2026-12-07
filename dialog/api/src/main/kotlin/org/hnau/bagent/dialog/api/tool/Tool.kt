package org.hnau.bagent.dialog.api.tool

import arrow.core.Either
import kotlinx.coroutines.flow.MutableStateFlow

data class Tool<I, S, E, O>(
    val createInitialState: () -> S,
    val execute: suspend (input: I, state: MutableStateFlow<S>) -> Either<E, O>,
) {

    companion object
}
