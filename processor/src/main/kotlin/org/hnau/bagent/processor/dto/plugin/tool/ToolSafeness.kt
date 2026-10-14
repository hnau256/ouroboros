package org.hnau.bagent.processor.dto.plugin.tool

import org.hnau.commons.gen.enumvalues.annotations.EnumValues
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.toEnum

@Fold(
    nonEmptyEntries = true,
)
@EnumValues
enum class ToolSafeness {

    Safe,
    Unsafe;

    companion object {

        val stringMapper: Mapper<String, ToolSafeness> = Mapper.toEnum<String, ToolSafeness>(
            extractValue = { name.lowercase() },
        )
    }
}