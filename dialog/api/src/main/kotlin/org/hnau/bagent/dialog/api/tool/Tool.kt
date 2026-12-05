package org.hnau.bagent.dialog.api.tool

import arrow.core.Either
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.KSerializer
import org.hnau.bagent.dto.markdown.MarkDown

data class Tool<I, S, E, O>(
    val description: String,
    val arguments: Arguments<I>,
    val describeArguments: (I) -> MarkDown,
    val stateSerializer: KSerializer<S>,
    val createInitialState: () -> S,
    val describeState: (S) -> MarkDown,
    val execute: suspend (arguments: I, state: MutableStateFlow<S>) -> Either<E, O>,
    val resultSerializer: KSerializer<O>,
    val describeResult: (O) -> MarkDown,
    val errorSerializer: KSerializer<E>,
    val errorToLLM: (E) -> String,
    val describeError: (E) -> MarkDown,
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
