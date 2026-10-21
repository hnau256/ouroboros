package org.hnau.bagent.dto.task

import kotlinx.serialization.Serializable
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.plus
import org.hnau.commons.kotlin.mapper.stringToUuid
import kotlin.jvm.JvmInline
import kotlin.uuid.Uuid

@Serializable
@JvmInline
value class TaskId(
    val id: Uuid,
) {

    companion object {

        val uuidMapper: Mapper<Uuid, TaskId> =
            Mapper(::TaskId, TaskId::id)

        val stringMapper: Mapper<String, TaskId> =
            Mapper.stringToUuid + uuidMapper

        fun new(): TaskId = Uuid
            .random()
            .let(uuidMapper.direct)
    }
}