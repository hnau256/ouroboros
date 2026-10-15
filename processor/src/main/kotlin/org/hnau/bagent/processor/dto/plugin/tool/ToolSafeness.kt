package org.hnau.bagent.processor.dto.plugin.tool

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.serialization.MappingKSerializer

@Fold
sealed interface ToolSafeness {

    @Serializable(with = Safe.Serializer::class)
    data object Safe : ToolSafeness {

        object Serializer : MappingKSerializer<String, Safe>(
            base = String.serializer(),
            mapper = Mapper(
                direct = { Safe },
                reverse = { "safe" },
            ),
        )
    }

    @Serializable(with = Unsafe.Serializer::class)
    data object Unsafe : ToolSafeness {

        object Serializer : MappingKSerializer<String, Unsafe>(
            base = String.serializer(),
            mapper = Mapper(
                direct = { Unsafe },
                reverse = { "unsafe" },
            ),
        )
    }
}
