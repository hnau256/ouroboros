package org.hnau.bagent.processor.utils

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class PatchableSource<out T, out P>(
    val initial: T,
    val patches: ReceiveChannel<P>,
)

fun <T, P> StateFlow<T>.toPatchableSource(
    scope: CoroutineScope,
    calcPatch: (from: T, to: T) -> P,
): PatchableSource<T, P> {
    val actual = value
    val patches = Channel<P>()
    scope.launch {
        try {
            var previous = actual
            this@toPatchableSource.collect { value ->
                if (value != previous) {
                    patches.send(calcPatch(previous, value))
                    previous = value
                }
            }
        } finally {
            patches.close()
        }
    }
    return PatchableSource(
        initial = actual,
        patches = patches,
    )
}

fun <T, P> PatchableSource<T, P>.toStateFlow(
    scope: CoroutineScope,
    applyPatch: (T, P) -> T,
): StateFlow<T> {
    val result = MutableStateFlow(initial)
    scope.launch {
        for (patch in patches) {
            result.value = applyPatch(result.value, patch)
        }
    }
    return result
}
