package org.hnau.bagent.processor.utils

import kotlinx.coroutines.flow.Flow

fun interface PatchableSource<T, P> {

    suspend fun getActualWithPatches(): Pair<Versioned<T>, Flow<Versioned<P>>>
}