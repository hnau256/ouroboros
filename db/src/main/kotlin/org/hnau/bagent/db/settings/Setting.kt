package org.hnau.bagent.db.settings

import kotlinx.coroutines.flow.StateFlow

interface Setting<S, T> {

    val value: StateFlow<S>

    suspend fun <R> access(
        block: suspend (S) -> Pair<T, R>,
    ): R
}

