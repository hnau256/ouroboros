package org.hnau.bagent.dialog.api

import kotlinx.serialization.Serializable
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.plus
import org.hnau.commons.kotlin.mapper.stringToUuid
import kotlin.jvm.JvmInline
import kotlin.uuid.Uuid

@Serializable
@JvmInline
value class DialogId(
    val id: Uuid,
) {

    companion object {

        val uuidMapper: Mapper<Uuid, DialogId> =
            Mapper(::DialogId, DialogId::id)

        val stringMapper: Mapper<String, DialogId> =
            Mapper.stringToUuid + uuidMapper

        fun new(): DialogId = Uuid
            .random()
            .let(uuidMapper.direct)
    }
}