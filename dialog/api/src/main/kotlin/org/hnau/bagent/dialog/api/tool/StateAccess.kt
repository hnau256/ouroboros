package org.hnau.bagent.dialog.api.tool

import arrow.optics.Lens

interface StateAccess<C> {

    suspend fun <R> access(block: suspend (C) -> Pair<C, R>): R
}

suspend fun <C> StateAccess<C>.update(
    transform: suspend (C) -> C,
) {
    access { state -> transform(state) to Unit }
}

suspend fun <C> StateAccess<C>.read(): C = access { state -> state to state }

fun <W, P> StateAccess<W>.map(
    lens: Lens<W, P>,
): StateAccess<P> = object : StateAccess<P> {

    override suspend fun <R> access(
        block: suspend (P) -> Pair<P, R>,
    ): R = this@map.access { whole ->
        val (part, result) = block(lens.get(whole))
        lens.set(whole, part) to result
    }
}
