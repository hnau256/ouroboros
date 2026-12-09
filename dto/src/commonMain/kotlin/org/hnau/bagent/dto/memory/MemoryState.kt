package org.hnau.bagent.dto.memory

import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.time.Timestamped
import kotlin.time.Instant

@Serializable
data class MemoryState(
    val records: List<Timestamped<MarkDown>> = emptyList(),
    val readUpTo: Instant? = null,
) {

    companion object {

        val Empty: MemoryState = MemoryState()
    }
}
