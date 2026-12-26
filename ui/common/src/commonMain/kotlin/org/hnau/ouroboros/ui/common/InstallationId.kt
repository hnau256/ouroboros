package org.hnau.ouroboros.ui.common

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline
import kotlin.uuid.Uuid

@Serializable
@JvmInline
value class InstallationId private constructor(
    val uuid: Uuid,
) {

    companion object {

        fun new(): InstallationId = InstallationId(
            uuid = Uuid.random(),
        )

        fun tryCreate(
            raw: String,
        ): InstallationId? = raw
            .trim()
            .let(Uuid::parseOrNull)
            ?.let(::InstallationId)
    }
}
