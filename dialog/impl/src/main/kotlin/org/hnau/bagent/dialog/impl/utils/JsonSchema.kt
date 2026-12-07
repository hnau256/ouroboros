package org.hnau.bagent.dialog.impl.utils

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementDescriptors
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.foldNullable

internal fun SerialDescriptor.toJsonSchema(): JsonObject =
    toJsonSchema(visiting = emptySet())

@OptIn(ExperimentalSerializationApi::class)
private fun SerialDescriptor.toJsonSchema(
    visiting: Set<String>,
): JsonObject = (serialName in visiting).foldBoolean(
    ifTrue = { JsonObject(emptyMap()) },
    ifFalse = { buildSchema(visiting + serialName).withNullability(isNullable) },
)

@OptIn(ExperimentalSerializationApi::class)
private fun SerialDescriptor.buildSchema(
    nested: Set<String>,
): JsonObject = when (kind) {
    PrimitiveKind.BOOLEAN -> typeSchema("boolean")
    PrimitiveKind.BYTE, PrimitiveKind.SHORT, PrimitiveKind.INT, PrimitiveKind.LONG -> typeSchema("integer")
    PrimitiveKind.FLOAT, PrimitiveKind.DOUBLE -> typeSchema("number")
    PrimitiveKind.CHAR, PrimitiveKind.STRING -> typeSchema("string")
    SerialKind.ENUM -> buildJsonObject {
        put("type", "string")
        putJsonArray("enum") { elementNames.forEach(::add) }
    }

    StructureKind.LIST -> buildJsonObject {
        put("type", "array")
        put("items", getElementDescriptor(0).toJsonSchema(nested))
    }

    StructureKind.MAP -> buildJsonObject {
        put("type", "object")
        put("additionalProperties", getElementDescriptor(1).toJsonSchema(nested))
    }

    StructureKind.CLASS -> isInline.foldBoolean(
        ifTrue = { getElementDescriptor(0).toJsonSchema(nested) },
        ifFalse = { objectSchema(nested, discriminator = null) },
    )

    StructureKind.OBJECT -> objectSchema(nested, discriminator = null)
    PolymorphicKind.SEALED -> buildJsonObject {
        putJsonArray("oneOf") {
            getElementDescriptor(1).elementDescriptors.forEach { subclass ->
                add(subclass.objectSchema(nested, discriminator = subclass.serialName))
            }
        }
    }

    PolymorphicKind.OPEN, SerialKind.CONTEXTUAL -> JsonObject(emptyMap())
}

private fun JsonObject.withNullability(
    isNullable: Boolean,
): JsonObject = isNullable.foldBoolean(
    ifTrue = {
        buildJsonObject {
            putJsonArray("anyOf") {
                add(this@withNullability)
                add(typeSchema("null"))
            }
        }
    },
    ifFalse = { this },
)

@OptIn(ExperimentalSerializationApi::class)
private fun SerialDescriptor.objectSchema(
    visiting: Set<String>,
    discriminator: String?,
): JsonObject = buildJsonObject {
    put("type", "object")
    putJsonObject("properties") {
        discriminator.foldNullable(
            ifNull = {},
            ifNotNull = { discriminator ->
                putJsonObject(DialogJson.configuration.classDiscriminator) {
                    put("const", discriminator)
                }
            },
        )
        repeat(elementsCount) { index ->
            put(getElementName(index), getElementDescriptor(index).toJsonSchema(visiting))
        }
    }
    putJsonArray("required") {
        discriminator.foldNullable(
            ifNull = {},
            ifNotNull = { add(DialogJson.configuration.classDiscriminator) },
        )
        repeat(elementsCount) { index ->
            isElementOptional(index).foldBoolean(
                ifTrue = {},
                ifFalse = { add(getElementName(index)) },
            )
        }
    }
    put("additionalProperties", false)
}

private fun typeSchema(
    type: String,
): JsonObject = JsonObject(
    mapOf("type" to JsonPrimitive(type)),
)
