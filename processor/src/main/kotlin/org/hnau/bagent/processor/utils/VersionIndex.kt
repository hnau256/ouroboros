package org.hnau.bagent.processor.utils

import org.hnau.commons.kotlin.mapper.Mapper

@JvmInline
value class VersionIndex(
    val index: Long,
) {

    val next: VersionIndex
        get() = VersionIndex(
            index = index + 1
        )

    companion object {

        val longMapper: Mapper<Long, VersionIndex> =
            Mapper(::VersionIndex, VersionIndex::index)
    }
}