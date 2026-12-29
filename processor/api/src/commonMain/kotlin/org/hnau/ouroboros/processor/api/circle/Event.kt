package org.hnau.ouroboros.processor.api.circle

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

@JvmInline
@Serializable
value class Event(
    val content: String,
)