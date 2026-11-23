package org.hnau.bagent.db

import org.hnau.commons.kotlin.mapper.Mapper

@JvmInline
value class SessionTokenHash(
    val hash: String,
) {

    companion object {

        val stringMapper: Mapper<String, SessionTokenHash> =
            Mapper(::SessionTokenHash, SessionTokenHash::hash)
    }
}
