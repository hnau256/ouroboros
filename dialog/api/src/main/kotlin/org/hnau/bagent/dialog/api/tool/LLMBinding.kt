package org.hnau.bagent.dialog.api.tool

import kotlinx.serialization.KSerializer

data class LLMBinding<A, E, O>(
    val description: String,
    val arguments: Arguments<A>,
    val resultToLLM: (O) -> String,
    val errorToLLM: (E) -> String,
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
