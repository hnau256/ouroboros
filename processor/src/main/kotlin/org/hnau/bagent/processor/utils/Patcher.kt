package org.hnau.bagent.processor.utils

data class Patcher<T, P>(
    val extract: (from: T, to: T) -> P,
    val apply: (from: T, patch: P) -> T,
)