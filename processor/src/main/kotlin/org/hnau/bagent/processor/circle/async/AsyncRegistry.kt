package org.hnau.bagent.processor.circle.async

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial

class AsyncRegistry(
    scope: CoroutineScope,
    onAsyncCompleted: suspend (AsyncDescription, AsyncResult) -> Unit,
) {

    val active: StateFlow<List<AsyncDescription>>
        field: MutableStateFlow<List<AsyncDescription>> = emptyList<AsyncDescription>().toMutableStateFlowAsInitial()

    suspend fun
}