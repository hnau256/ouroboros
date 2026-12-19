package org.hnau.ouroboros.ui.common

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline
import kotlin.uuid.Uuid

@Serializable
@JvmInline
value class InstallationId(
    val uuid: Uuid,
) {

    companion object {

        fun new(): InstallationId = InstallationId(
            uuid = Uuid.random(),
        )
    }
}
