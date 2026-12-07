package org.hnau.bagent.llm.impl

import ai.koog.agents.core.tools.ToolParameterDescriptor
import org.hnau.bagent.llm.api.ToolDescriptor
import org.hnau.bagent.llm.api.ToolParameter
import org.hnau.bagent.llm.api.ToolParameterType
import org.hnau.bagent.llm.api.fold
import ai.koog.agents.core.tools.ToolDescriptor as KoogToolDescriptor
import ai.koog.agents.core.tools.ToolParameterType as KoogToolParameterType

internal fun ToolDescriptor.toKoogToolDescriptor(): KoogToolDescriptor = KoogToolDescriptor(
    name = id.id,
    description = description,
    requiredParameters = requiredParameters.map(ToolParameter::toKoogParameter),
    optionalParameters = optionalParameters.map(ToolParameter::toKoogParameter),
)

private fun ToolParameter.toKoogParameter(): ToolParameterDescriptor = ToolParameterDescriptor(
    name = name,
    description = description,
    type = type.toKoogType(),
)

private fun ToolParameterType.toKoogType(): KoogToolParameterType = fold(
    ifText = { KoogToolParameterType.String },
    ifInteger = { KoogToolParameterType.Integer },
    ifNumber = { KoogToolParameterType.Float },
    ifBool = { KoogToolParameterType.Boolean },
    ifNull = { KoogToolParameterType.Null },
    ifEnum = { values -> KoogToolParameterType.Enum(values.toTypedArray()) },
    ifArray = { items -> KoogToolParameterType.List(items.toKoogType()) },
    ifObject = { requiredProperties, optionalProperties, additionalProperties ->
        KoogToolParameterType.Object(
            properties = (requiredProperties + optionalProperties).map(ToolParameter::toKoogParameter),
            requiredProperties = requiredProperties.map(ToolParameter::name),
            additionalProperties = additionalProperties.fold(
                ifForbidden = { false },
                ifTyped = { true },
            ),
            additionalPropertiesType = additionalProperties.fold(
                ifForbidden = { null },
                ifTyped = { type -> type.toKoogType() },
            ),
        )
    },
    ifAnyOf = { variants ->
        KoogToolParameterType.AnyOf(
            variants
                .map { variant ->
                    ToolParameterDescriptor(
                        name = "",
                        description = "",
                        type = variant.toKoogType(),
                    )
                }
                .toTypedArray()
        )
    },
)
