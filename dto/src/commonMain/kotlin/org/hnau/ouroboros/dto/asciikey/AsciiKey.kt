package org.hnau.ouroboros.dto.asciikey

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import org.hnau.commons.kotlin.mapper.Mapper
import kotlin.jvm.JvmInline

@Serializable(with = AsciiKeySerializer::class)
@JvmInline
value class AsciiKey(
    val index: Int,
) {

    val code: String
        get() = encode(index)

    fun nextOrNull(): AsciiKey? = index
        .takeIf { current -> current in 0 until MAX_INDEX - 1 }
        ?.let { current -> AsciiKey(current + 1) }

    companion object {

        private const val ALPHABET = "0123456789abcdefghjkmnpqrstvwxyz"
        private const val BITS_PER_CHAR = 5
        const val KEY_LENGTH = 6
        private const val KEY_BITS = KEY_LENGTH * BITS_PER_CHAR
        private const val MAX_INDEX = 1 shl KEY_BITS
        private const val HALF_BITS = KEY_BITS / 2
        private const val HALF_MASK = (1 shl HALF_BITS) - 1
        private const val ROUNDS = 4
        private const val SYMBOL_MASK = (1 shl BITS_PER_CHAR) - 1

        fun tryParse(
            raw: String,
        ): AsciiKey? = raw
            .trim()
            .removeSurrounding(
                prefix = "[",
                suffix = "]",
            )
            .trim()
            .lowercase()
            .let(::decode)
            ?.let(::AsciiKey)

        val stringMapper: Mapper<String, AsciiKey> = Mapper(
            direct = { raw ->
                tryParse(raw)
                    ?: error("Invalid AsciiKey \"$raw\".")
            },
            reverse = AsciiKey::code,
        )

        private fun encode(
            index: Int,
        ): String {
            val permuted = permute(index)
            return buildString(KEY_LENGTH) {
                (KEY_BITS - BITS_PER_CHAR downTo 0 step BITS_PER_CHAR).forEach { shift ->
                    append(ALPHABET[(permuted ushr shift) and SYMBOL_MASK])
                }
            }
        }

        private fun decode(
            raw: String,
        ): Int? {
            if (raw.length != KEY_LENGTH) {
                return null
            }
            var encoded = 0
            raw.forEach { char ->
                val digit = ALPHABET.indexOf(char)
                if (digit < 0) {
                    return null
                }
                encoded = (encoded shl 5) or digit
            }
            return invertPermutation(encoded)
        }

        private fun permute(
            index: Int,
        ): Int {
            var left = (index ushr HALF_BITS) and HALF_MASK
            var right = index and HALF_MASK
            repeat(ROUNDS) { round ->
                val nextLeft = right
                val nextRight = left xor roundFunction(
                    round = round,
                    value = right,
                )
                left = nextLeft
                right = nextRight
            }
            return (left shl HALF_BITS) or right
        }

        private fun invertPermutation(
            value: Int,
        ): Int {
            var left = (value ushr HALF_BITS) and HALF_MASK
            var right = value and HALF_MASK
            for (round in ROUNDS - 1 downTo 0) {
                val previousLeft = right xor roundFunction(
                    round = round,
                    value = left,
                )
                val previousRight = left
                left = previousLeft
                right = previousRight
            }
            return (left shl HALF_BITS) or right
        }

        private fun roundFunction(
            round: Int,
            value: Int,
        ): Int {
            var result = value xor ((round + 1) * 0x9E37)
            result = result xor (result ushr 5)
            result *= 0x45D9
            result = result xor (result ushr 7)
            return result and HALF_MASK
        }
    }
}

object AsciiKeySerializer : KSerializer<AsciiKey> {

    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(
        serialName = "AsciiKey",
        kind = PrimitiveKind.STRING,
    )

    override fun serialize(
        encoder: Encoder,
        value: AsciiKey,
    ) {
        encoder.encodeString(value.code)
    }

    override fun deserialize(
        decoder: Decoder,
    ): AsciiKey {
        val raw = decoder.decodeString()
        return AsciiKey
            .tryParse(raw)
            ?: throw SerializationException("Invalid AsciiKey \"$raw\".")
    }
}
