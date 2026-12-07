package org.hnau.bagent.dialog.impl.utils

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

internal inline fun <reified T> List<StateFlow<T>>.combineAll(
    scope: CoroutineScope,
): StateFlow<List<T>> = combine(this) { values -> values.toList() }.stateIn(
    scope = scope,
    started = SharingStarted.Eagerly,
    initialValue = map(StateFlow<T>::value),
)
