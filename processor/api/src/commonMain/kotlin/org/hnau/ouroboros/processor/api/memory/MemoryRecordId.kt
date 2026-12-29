package org.hnau.ouroboros.processor.api.memory

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.plus
import org.hnau.ouroboros.dto.asciikey.AsciiKey
import org.hnau.ouroboros.dto.asciikey.AsciiKeySerializer
import kotlin.jvm.JvmInline

@Serializable(with = MemoryRecordIdSerializer::class)
@JvmInline
value class MemoryRecordId(
    val key: AsciiKey,
) {

    companion object {

        val keyMapper: Mapper<AsciiKey, MemoryRecordId> =
            Mapper(::MemoryRecordId, MemoryRecordId::key)

        val stringMapper: Mapper<String, MemoryRecordId> =
            AsciiKey.stringMapper + keyMapper
    }
}

object MemoryRecordIdSerializer : KSerializer<MemoryRecordId> {

    override val descriptor: SerialDescriptor = AsciiKeySerializer.descriptor

    override fun serialize(
        encoder: Encoder,
        value: MemoryRecordId,
    ) {
        AsciiKeySerializer.serialize(
            encoder = encoder,
            value = value.key,
        )
    }

    override fun deserialize(
        decoder: Decoder,
    ): MemoryRecordId = MemoryRecordId(
        key = AsciiKeySerializer.deserialize(decoder),
    )
}
