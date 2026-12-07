package org.hnau.bagent.llm.api

import arrow.core.NonEmptyList
import org.hnau.commons.gen.fold.annotations.Fold

data class ToolParameter(
    val name: String,
    val description: String,
    val type: ToolParameterType,
)

@Fold
sealed interface ToolParameterType {

    data object Text : ToolParameterType

    data object Integer : ToolParameterType

    data object Number : ToolParameterType

    data object Bool : ToolParameterType

    data object Null : ToolParameterType

    data class Enum(
        val values: NonEmptyList<String>,
    ) : ToolParameterType

    data class Array(
        val items: ToolParameterType,
    ) : ToolParameterType

    data class Object(
        val requiredProperties: List<ToolParameter>,
        val optionalProperties: List<ToolParameter>,
        val additionalProperties: AdditionalProperties,
    ) : ToolParameterType

    data class AnyOf(
        val variants: NonEmptyList<ToolParameterType>,
    ) : ToolParameterType
}

@Fold
sealed interface AdditionalProperties {

    data object Forbidden : AdditionalProperties

    data class Typed(
        val type: ToolParameterType,
    ) : AdditionalProperties
}
