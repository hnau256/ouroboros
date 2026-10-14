package org.hnau.bagent.processor.utils

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.any
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.zip
import kotlinx.coroutines.launch
import org.hnau.commons.kotlin.coroutines.flow.state.runningFoldState

fun <T, P> StateFlow<T>.toPatchableSource(
    scope: CoroutineScope,
    calcPatch: (from: T, to: T) -> P,
): PatchableSource<T, P> {
    val versioned = runningFoldState(
        scope = scope,
        createInitial = { value ->
            Versioned(
                value = value,
                version = VersionIndex(0),
            )
        },
        operation = { previous, value ->
            Versioned(
                value = value,
                version = previous.version.next,
            )
        },
    )
    return PatchableSource {
        val actual = versioned.value
        val patches: Flow<Versioned<P>> = versioned
            .zip(versioned.drop(1)) { from, to ->
                Versioned(
                    value = calcPatch(from.value, to.value),
                    version = to.version,
                )
            }
        actual to patches
    }
}

suspend fun <T, P> PatchableSource<T, P>.toStateFlow(
    scope: CoroutineScope,
    applyPatch: (T, P) -> T,
): StateFlow<T> {
    val (initialActual, initialPatches) = getActualWithPatches()
    val result = MutableStateFlow(initialActual.value)
    scope.launch {
        var actual = initialActual
        var patches = initialPatches
        while (true) {
            result.value = actual.value
            val outOfSync = patches.any { patch ->
                if (patch.version != actual.version.next) {
                    true
                } else {
                    actual = Versioned(
                        value = applyPatch(actual.value, patch.value),
                        version = patch.version,
                    )
                    result.value = actual.value
                    false
                }
            }
            if (!outOfSync) {
                return@launch
            }
            val resynced = getActualWithPatches()
            actual = resynced.first
            patches = resynced.second
        }
    }
    return result
}
