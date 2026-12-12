package org.hnau.bagent.processor.circle.async

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.markdown.MarkDown
import kotlin.time.Instant

@Serializable
sealed interface AsyncType {

    suspend fun execute(): AsyncResult

    @Serializable
    @SerialName("alarm")
    data class Alarm(
        val instant: Instant,
    ) : AsyncType {

        override suspend fun execute(): AsyncResult {
            TODO()
            return AsyncResult(MarkDown("Alarm!"))
        }
    }
}