package org.hnau.ouroboros.processor.impl.circle.tool

import ai.koog.agents.core.tools.annotations.LLMDescription
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import org.hnau.ouroboros.processor.impl.tool.llmDescribedDescriptor
import kotlin.time.Instant

@Serializable(with = Timestamp.Serializer::class)
@LLMDescription(Timestamp.LLM_DESCRIPTION)
@JvmInline
internal value class Timestamp(
    val instant: Instant,
) {

    companion object {

        const val LLM_DESCRIPTION: String =
            "An ISO 8601 timestamp with timezone, for example 2026-01-31T14:30:00Z"
    }

    data object Serializer : KSerializer<Timestamp> {

        override val descriptor: SerialDescriptor = llmDescribedDescriptor<Timestamp>(
            base = PrimitiveSerialDescriptor(
                serialName = "Timestamp",
                kind = PrimitiveKind.STRING,
            ),
        )

        override fun serialize(
            encoder: Encoder,
            value: Timestamp,
        ) {
            encoder.encodeString(value.instant.toString())
        }

        override fun deserialize(
            decoder: Decoder,
        ): Timestamp = Instant
            .parse(decoder.decodeString())
            .let(::Timestamp)
    }
}