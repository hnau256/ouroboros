package org.hnau.bagent.ui.server.utils

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import org.hnau.commons.kotlin.foldBoolean
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class SavedSkeletons<K : Any, S>(
    private val scope: CoroutineScope,
    private val serializer: KSerializer<S>,
    private val createDefault: () -> S,
    private val load: (K) -> String?,
    private val save: suspend (key: K, json: String) -> Unit,
    private val onError: (Throwable) -> Unit,
    private val saveInterval: Duration = 5.seconds,
) {

    private data class Entry<S>(
        val skeleton: S,
        val connections: Int,
        val savedJson: String?,
    )

    private val mutex: Mutex = Mutex()

    private val entries: MutableStateFlow<Map<K, Entry<S>>> = MutableStateFlow(emptyMap())

    init {
        scope.launch { saveLoop() }
    }

    suspend fun acquire(
        key: K,
        connectionScope: CoroutineScope,
    ): S {
        val skeleton = mutex.withLock {
            val entry = entries.value[key]
                ?.let { existing -> existing.copy(connections = existing.connections + 1) }
                ?: Entry(
                    skeleton = loadSkeleton(key),
                    connections = 1,
                    savedJson = null,
                )
            entries.value += key to entry
            entry.skeleton
        }
        connectionScope.coroutineContext.job.invokeOnCompletion {
            scope.launch { release(key) }
        }
        return skeleton
    }

    private suspend fun release(
        key: K,
    ) {
        mutex.withLock {
            entries.value[key]?.let { entry ->
                entries.value += key to entry.copy(connections = entry.connections - 1)
            }
            saveEntries(setOf(key))
        }
    }

    private suspend fun saveLoop() {
        try {
            while (true) {
                delay(saveInterval)
                mutex.withLock { saveEntries(entries.value.keys) }
            }
        } finally {
            withContext(NonCancellable) {
                mutex.withLock { saveEntries(entries.value.keys) }
            }
        }
    }

    private suspend fun saveEntries(
        keys: Set<K>,
    ) {
        keys.forEach { key ->
            entries.value[key]?.let { entry ->
                val json = skeletonJson.encodeToString(serializer, entry.skeleton)
                val saved = (entry.savedJson == json).foldBoolean(
                    ifTrue = { entry },
                    ifFalse = { trySave(key, json, entry) },
                )
                entries.value = (saved.connections <= 0 && saved.savedJson == json).foldBoolean(
                    ifTrue = { entries.value - key },
                    ifFalse = { entries.value + (key to saved) },
                )
            }
        }
    }

    private suspend fun trySave(
        key: K,
        json: String,
        entry: Entry<S>,
    ): Entry<S> = try {
        save(key, json)
        entry.copy(savedJson = json)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        onError(error)
        entry
    }

    private fun loadSkeleton(
        key: K,
    ): S = load(key)
        ?.let { json -> runCatching { skeletonJson.decodeFromString(serializer, json) }.getOrNull() }
        ?: createDefault()

    private companion object {

        val skeletonJson: Json = Json {
            ignoreUnknownKeys = true
        }
    }
}
