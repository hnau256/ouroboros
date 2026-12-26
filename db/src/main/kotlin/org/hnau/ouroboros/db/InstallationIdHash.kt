package org.hnau.ouroboros.db

import org.hnau.commons.kotlin.mapper.Mapper

@JvmInline
value class InstallationIdHash private constructor(
    private val hash: String,
) {

    companion object {

        val stringMapper: Mapper<String, InstallationIdHash> =
            Mapper(::InstallationIdHash, InstallationIdHash::hash)
    }
}
