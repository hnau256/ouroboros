package org.hnau.bagent.processor.circle.async

import kotlinx.serialization.Serializable

@Serializable
data class AsyncInfo(
    val type: AsyncType,
    val description: AsyncDescription,
)