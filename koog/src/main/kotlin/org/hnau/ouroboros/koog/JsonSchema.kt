package org.hnau.ouroboros.koog

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.SerialDescriptor
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.ouroboros.dialog.api.tool.LlmDescription
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementDescriptors
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

internal fun SerialDescriptor.toJsonSchema(): JsonObject = toJsonSchema(
    visiting = emptySet(),
)

@OptIn(ExperimentalSerializationApi::class)
private fun SerialDescriptor.toJsonSchema(
    visiting: Set<String>,
): JsonObject {
    if (serialName in visiting) {
        return JsonObject(emptyMap())
    }
    val nested = visiting + serialName
    val schema = when (kind) {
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
    val described = descriptionOrNull()
        ?.let { description ->
            JsonObject(schema + mapOf("description" to JsonPrimitive(description)))
        }
        ?: schema
    return isNullable.foldBoolean(
        ifTrue = {
            buildJsonObject {
                putJsonArray("anyOf") {
                    add(described)
                    add(typeSchema("null"))
                }
            }
        },
        ifFalse = { described },
    )
}

@OptIn(ExperimentalSerializationApi::class)
private fun SerialDescriptor.objectSchema(
    visiting: Set<String>,
    discriminator: String?,
): JsonObject = buildJsonObject {
    put("type", "object")
    putJsonObject("properties") {
        discriminator?.let { discriminator ->
            putJsonObject(CLASS_DISCRIMINATOR) {
                put("const", discriminator)
            }
        }
        repeat(elementsCount) { index ->
            val propertyDescription = getElementAnnotations(index)
                .filterIsInstance<LlmDescription>()
                .firstOrNull()
                ?.value
            val elementDescription = getElementDescriptor(index)
                .annotations
                .filterIsInstance<LlmDescription>()
                .firstOrNull()
                ?.value
            val description = propertyDescription ?: elementDescription
            val propertySchema = getElementDescriptor(index).toJsonSchema(visiting)
            put(
                getElementName(index),
                description?.let { value ->
                    JsonObject(propertySchema + mapOf("description" to JsonPrimitive(value)))
                } ?: propertySchema,
            )
        }
    }
    putJsonArray("required") {
        discriminator?.let { add(CLASS_DISCRIMINATOR) }
        repeat(elementsCount) { index ->
            if (!isElementOptional(index)) {
                add(getElementName(index))
            }
        }
    }
    put("additionalProperties", false)
}

private fun SerialDescriptor.descriptionOrNull(): String? =
    annotations
        .filterIsInstance<LlmDescription>()
        .firstOrNull()
        ?.value

private fun typeSchema(
    type: String,
): JsonObject = JsonObject(
    mapOf("type" to JsonPrimitive(type)),
)

private const val CLASS_DISCRIMINATOR = "type"


