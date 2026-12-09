package org.hnau.bagent.memory.impl

import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.time.Timestamped
import kotlin.time.Instant

@Serializable
internal data class MemoryState(
    val records: List<Timestamped<MarkDown>> = emptyList(),
    val readUpTo: Instant? = null,
) {

    companion object {

        val Empty: MemoryState = MemoryState()
    }
}
