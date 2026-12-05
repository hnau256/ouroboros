@file:UseSerializers(
    NonEmptyListSerializer::class,
)

package org.hnau.bagent.dialog.api.message

import arrow.core.NonEmptyList
import arrow.core.serialization.NonEmptyListSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

@Serializable
data class RequestMessage(
    val parts: NonEmptyList<Message>,
    val role: RequestRole,
)