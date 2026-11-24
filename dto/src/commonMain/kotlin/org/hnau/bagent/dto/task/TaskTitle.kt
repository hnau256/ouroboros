package org.hnau.bagent.dto.task

import kotlinx.serialization.Serializable
import org.hnau.commons.kotlin.mapper.Mapper
import kotlin.jvm.JvmInline

@Serializable
@JvmInline
value class TaskTitle(
    val title: String,
) {

    companion object {

        val stringMapper: Mapper<String, TaskTitle> =
            Mapper(::TaskTitle, TaskTitle::title)
    }
}
