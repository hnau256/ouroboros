package org.hnau.bagent.processor.utils

data class Versioned<out T>(
    val value: T,
    val version: VersionIndex,
)