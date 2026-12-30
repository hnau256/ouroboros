package org.hnau.ouroboros.dialog.api.tool

import kotlinx.serialization.SealedSerializationApi
import kotlinx.serialization.SerialInfo
import kotlinx.serialization.descriptors.SerialDescriptor

@SerialInfo
@Target(
    AnnotationTarget.PROPERTY,
    AnnotationTarget.CLASS,
)
@Retention(AnnotationRetention.RUNTIME)
annotation class LlmDescription(
    val value: String,
)

@OptIn(SealedSerializationApi::class)
fun SerialDescriptor.withLlmDescription(
    description: String,
): SerialDescriptor = object : SerialDescriptor by this {

    override val annotations: List<Annotation> = this@withLlmDescription.annotations + LlmDescription(description)
}
