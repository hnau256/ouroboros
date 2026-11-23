package org.hnau.bagent.ui.common.auth

import kotlinx.serialization.Serializable
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.plus
import org.hnau.commons.kotlin.mapper.stringToUuid
import kotlin.jvm.JvmInline
import kotlin.uuid.Uuid

@Serializable
@JvmInline
value class SessionToken(
    val uuid: Uuid,
) {

    companion object {

        val uuidMapper: Mapper<Uuid, SessionToken> =
            Mapper(::SessionToken, SessionToken::uuid)

        val stringMapper: Mapper<String, SessionToken> =
            Mapper.stringToUuid + uuidMapper

        fun new(): SessionToken = Uuid
            .random()
            .let(uuidMapper.direct)
    }
}
