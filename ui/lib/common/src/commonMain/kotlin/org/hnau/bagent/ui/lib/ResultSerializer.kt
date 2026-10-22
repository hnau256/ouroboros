package org.hnau.bagent.ui.lib

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.encoding.decodeStructure
import kotlinx.serialization.encoding.encodeStructure

class ResultSerializer<O>(
    private val valueSerializer: KSerializer<O>,
) : KSerializer<Result<O>> {

    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("Result") {
        element(
            elementName = "value",
            descriptor = valueSerializer.descriptor,
            isOptional = true,
        )
        element(
            elementName = "error",
            descriptor = String.serializer().descriptor,
            isOptional = true,
        )
    }

    override fun serialize(
        encoder: Encoder,
        value: Result<O>,
    ) {
        encoder.encodeStructure(descriptor) {
            value.fold(
                onSuccess = { data ->
                    encodeSerializableElement(
                        descriptor = descriptor,
                        index = 0,
                        serializer = valueSerializer,
                        value = data,
                    )
                },
                onFailure = { error ->
                    encodeStringElement(
                        descriptor = descriptor,
                        index = 1,
                        value = error.message
                            ?: error::class.simpleName
                            ?: "Unknown error",
                    )
                },
            )
        }
    }

    override fun deserialize(
        decoder: Decoder,
    ): Result<O> = decoder.decodeStructure(descriptor) {
        var result: Result<O>? = null

        while (true) {
            when (val index = decodeElementIndex(descriptor)) {
                CompositeDecoder.DECODE_DONE -> break

                0 -> result = Result.success(
                    decodeSerializableElement(
                        descriptor = descriptor,
                        index = 0,
                        deserializer = valueSerializer,
                    )
                )

                1 -> result = Result.failure(
                    Exception(
                        decodeStringElement(
                            descriptor = descriptor,
                            index = 1,
                        )
                    )
                )

                else -> error("Unexpected element index: $index")
            }
        }

        result ?: Result.failure(Exception("Malformed result payload"))
    }
}
