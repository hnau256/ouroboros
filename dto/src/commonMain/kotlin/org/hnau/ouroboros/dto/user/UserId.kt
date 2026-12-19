package org.hnau.ouroboros.dto.user

import kotlinx.serialization.Serializable
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.plus
import org.hnau.commons.kotlin.mapper.stringToUuid
import kotlin.jvm.JvmInline
import kotlin.uuid.Uuid

@Serializable
@JvmInline
value class UserId(
    val id: Uuid,
) {

    companion object {

        val uuidMapper: Mapper<Uuid, UserId> =
            Mapper(::UserId, UserId::id)

        val stringMapper: Mapper<String, UserId> =
            Mapper.stringToUuid + uuidMapper

        fun new(): UserId = Uuid
            .random()
            .let(uuidMapper.direct)
    }
}
