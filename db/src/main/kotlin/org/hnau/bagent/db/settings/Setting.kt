package org.hnau.bagent.db.settings

import kotlinx.coroutines.flow.StateFlow

interface Setting<T> {

    val value: StateFlow<T>

    suspend fun <R> update(
        block: suspend (T) -> Pair<T, R>,
    ): R
}
