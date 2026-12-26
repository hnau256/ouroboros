package org.hnau.ouroboros.db.utils

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class WhileSubscribedCache<T : Any>(
    private val mutex: Mutex,
    private val load: suspend () -> T,
) {

    private val value: MutableStateFlow<T?> = MutableStateFlow(null)

    private var subscribersCount = 0

    val flow: Flow<T> = flow {
        subscribe()
        try {
            emitAll(value.filterNotNull())
        } finally {
            withContext(NonCancellable) {
                unsubscribe()
            }
        }
    }

    fun updateIfLoadedLocked(
        transform: (T) -> T,
    ) {
        check(mutex.isLocked)
        value.update { value ->
            value?.let(transform)
        }
    }

    private suspend fun subscribe() {
        mutex.withLock {
            if (value.value == null) {
                value.value = load()
            }
            subscribersCount++
        }
    }

    private suspend fun unsubscribe() {
        mutex.withLock {
            subscribersCount--
            if (subscribersCount == 0) {
                value.value = null
            }
        }
    }
}
