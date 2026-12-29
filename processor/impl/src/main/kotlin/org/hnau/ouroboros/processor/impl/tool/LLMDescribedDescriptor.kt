package org.hnau.ouroboros.processor.impl.tool

import ai.koog.agents.core.tools.annotations.LLMDescription
import kotlinx.serialization.SealedSerializationApi
import kotlinx.serialization.descriptors.SerialDescriptor

@OptIn(SealedSerializationApi::class)
internal inline fun <reified T> llmDescribedDescriptor(
    base: SerialDescriptor,
): SerialDescriptor = object : SerialDescriptor by base {

    override val annotations: List<Annotation> = T::class
        .java
        .getAnnotation(LLMDescription::class.java)
        ?.let(::listOf)
        ?: emptyList()
}