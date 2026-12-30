package org.hnau.ouroboros.dialog.api

import kotlinx.serialization.Serializable
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.plus
import org.hnau.commons.kotlin.mapper.stringToUuid
import kotlin.jvm.JvmInline
import kotlin.uuid.Uuid

@Serializable
@JvmInline
value class DialogId(
    val uuid: Uuid,
) {

    companion object {

        val stringMapper: Mapper<String, DialogId> =
            Mapper.stringToUuid + Mapper(::DialogId, DialogId::uuid)

        fun new(): DialogId = DialogId(
            uuid = Uuid.random(),
        )
    }
}

@Serializable
@JvmInline
value class DialogToolId(
    val value: String,
)

@Serializable
@JvmInline
value class ToolCallId(
    val value: String,
)
