package org.hnau.bagent.processor.circle.async

import kotlinx.coroutines.delay
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.toMapper
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@Serializable
sealed interface AsyncType {

    suspend fun execute(): AsyncResult

    @Serializable
    @SerialName("alarm")
    data class Alarm(
        private val instant: Instant,
    ) : AsyncType {

        override suspend fun execute(): AsyncResult {
            awaitInstant()
            return AsyncResult(MarkDown("Alarm!"))
        }

        private suspend fun awaitInstant() {
            while (true) {
                val remaining = instant - Clock.System.now()
                if (!remaining.isPositive()) {
                    return
                }
                delay(remaining.coerceAtMost(1.seconds))
            }
        }
    }

    companion object {

        val stringMapper: Mapper<String, AsyncType> = Json.toMapper(serializer())
    }
}