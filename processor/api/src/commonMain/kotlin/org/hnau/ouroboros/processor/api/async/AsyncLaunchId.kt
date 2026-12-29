package org.hnau.ouroboros.processor.api.async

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

@Serializable(with = AsyncLaunchIdSerializer::class)
@JvmInline
value class AsyncLaunchId(
    val key: AsciiKey,
) {

    companion object {

        val keyMapper: Mapper<AsciiKey, AsyncLaunchId> =
            Mapper(::AsyncLaunchId, AsyncLaunchId::key)

        val stringMapper: Mapper<String, AsyncLaunchId> =
            AsciiKey.stringMapper + keyMapper
    }
}

object AsyncLaunchIdSerializer : KSerializer<AsyncLaunchId> {

    override val descriptor: SerialDescriptor = AsciiKeySerializer.descriptor

    override fun serialize(
        encoder: Encoder,
        value: AsyncLaunchId,
    ) {
        AsciiKeySerializer.serialize(
            encoder = encoder,
            value = value.key,
        )
    }

    override fun deserialize(
        decoder: Decoder,
    ): AsyncLaunchId = AsyncLaunchId(
        key = AsciiKeySerializer.deserialize(decoder),
    )
}
