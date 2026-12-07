package org.hnau.bagent.dialog.impl.utils

import arrow.core.nonEmptyListOf
import arrow.core.toNonEmptyListOrNull
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementDescriptors
import kotlinx.serialization.descriptors.elementNames
import org.hnau.bagent.llm.api.AdditionalProperties
import org.hnau.bagent.llm.api.ToolParameter
import org.hnau.bagent.llm.api.ToolParameterType
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.foldNullable

internal fun SerialDescriptor.toToolParameterType(): ToolParameterType =
    toToolParameterType(visiting = emptySet())

private val anyObject: ToolParameterType = ToolParameterType.Object(
    requiredProperties = emptyList(),
    optionalProperties = emptyList(),
    additionalProperties = AdditionalProperties.Forbidden,
)

@OptIn(ExperimentalSerializationApi::class)
private fun SerialDescriptor.toToolParameterType(
    visiting: Set<String>,
): ToolParameterType = (serialName in visiting).foldBoolean(
    ifTrue = { anyObject },
    ifFalse = { buildType(visiting + serialName).withNullability(isNullable) },
)

@OptIn(ExperimentalSerializationApi::class)
private fun SerialDescriptor.buildType(
    nested: Set<String>,
): ToolParameterType = when (kind) {
    PrimitiveKind.BOOLEAN -> ToolParameterType.Bool
    PrimitiveKind.BYTE, PrimitiveKind.SHORT, PrimitiveKind.INT, PrimitiveKind.LONG -> ToolParameterType.Integer
    PrimitiveKind.FLOAT, PrimitiveKind.DOUBLE -> ToolParameterType.Number
    PrimitiveKind.CHAR, PrimitiveKind.STRING -> ToolParameterType.Text
    SerialKind.ENUM -> elementNames
        .toList()
        .toNonEmptyListOrNull()
        .foldNullable(
            ifNull = { ToolParameterType.Text },
            ifNotNull = { values -> ToolParameterType.Enum(values) },
        )

    StructureKind.LIST -> ToolParameterType.Array(
        items = getElementDescriptor(0).toToolParameterType(nested),
    )

    StructureKind.MAP -> ToolParameterType.Object(
        requiredProperties = emptyList(),
        optionalProperties = emptyList(),
        additionalProperties = AdditionalProperties.Typed(getElementDescriptor(1).toToolParameterType(nested)),
    )

    StructureKind.CLASS -> isInline.foldBoolean(
        ifTrue = { getElementDescriptor(0).toToolParameterType(nested) },
        ifFalse = { objectType(nested, discriminator = null) },
    )

    StructureKind.OBJECT -> objectType(nested, discriminator = null)
    PolymorphicKind.SEALED -> getElementDescriptor(1)
        .elementDescriptors
        .map { subclass -> subclass.objectType(nested, discriminator = subclass.serialName) }
        .toNonEmptyListOrNull()
        .foldNullable(
            ifNull = { anyObject },
            ifNotNull = { variants -> ToolParameterType.AnyOf(variants) },
        )

    PolymorphicKind.OPEN, SerialKind.CONTEXTUAL -> anyObject
}

private fun ToolParameterType.withNullability(
    isNullable: Boolean,
): ToolParameterType = isNullable.foldBoolean(
    ifTrue = { ToolParameterType.AnyOf(nonEmptyListOf(this, ToolParameterType.Null)) },
    ifFalse = { this },
)

@OptIn(ExperimentalSerializationApi::class)
private fun SerialDescriptor.objectType(
    visiting: Set<String>,
    discriminator: String?,
): ToolParameterType {
    val (optional, required) = (0 until elementsCount).partition(::isElementOptional)
    val toProperty = { index: Int ->
        ToolParameter(
            name = getElementName(index),
            description = "",
            type = getElementDescriptor(index).toToolParameterType(visiting),
        )
    }
    return ToolParameterType.Object(
        requiredProperties = discriminator.foldNullable(
            ifNull = { emptyList() },
            ifNotNull = { discriminator ->
                listOf(
                    ToolParameter(
                        name = DialogJson.configuration.classDiscriminator,
                        description = "",
                        type = ToolParameterType.Enum(nonEmptyListOf(discriminator)),
                    )
                )
            },
        ) + required.map(toProperty),
        optionalProperties = optional.map(toProperty),
        additionalProperties = AdditionalProperties.Forbidden,
    )
}
