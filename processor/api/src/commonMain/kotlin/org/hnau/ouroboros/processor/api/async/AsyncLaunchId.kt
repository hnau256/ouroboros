package org.hnau.ouroboros.processor.api.async

import kotlinx.serialization.Serializable
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.plus
import org.hnau.commons.kotlin.mapper.stringToUuid
import kotlin.jvm.JvmInline
import kotlin.uuid.Uuid

@Serializable
@JvmInline
value class AsyncLaunchId(
    val id: Uuid,
) {

    companion object {

        val uuidMapper: Mapper<Uuid, AsyncLaunchId> =
            Mapper(::AsyncLaunchId, AsyncLaunchId::id)

        val stringMapper: Mapper<String, AsyncLaunchId> =
            Mapper.stringToUuid + uuidMapper

        fun new(): AsyncLaunchId = Uuid
            .random()
            .let(uuidMapper.direct)
    }
}
