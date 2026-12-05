package org.hnau.bagent.dialog.api.tool

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.KSerializer

data class Tool<I, S, O>(
    val description: String,
    val arguments: Arguments<I>,
    val stateSerializer: KSerializer<S>,
    val createInitialState: () -> S,
    val resultSerializer: KSerializer<O>,
    val execute: suspend (arguments: I, state: MutableStateFlow<S>) -> O,
) {

    sealed interface Arguments<T> {

        data object Zero : Arguments<Unit>

        data class One<T>(
            val first: Argument<T>,
        ) : Arguments<T>

        data class Two<A, B, R>(
            val first: Argument<A>,
            val second: Argument<B>,
            val build: (A, B) -> R,
        ) : Arguments<R>
    }

    data class Argument<T>(
        val name: String,
        val description: String,
        val serializer: KSerializer<T>,
    )
}
