package org.hnau.ouroboros.ui.client.model.memory

import arrow.core.NonEmptyList
import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.stickNotNull
import org.hnau.ouroboros.processor.api.memory.MemoryRecordAge
import org.hnau.ouroboros.ui.common.MemoryState

class MemoryModel(
    private val scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val memoryState: MemoryState
    }

    data class Record(
        val age: MemoryRecordAge,
        val content: String,
    )

    val records: StateFlow<StateFlow<NonEmptyList<Record>>?> =
        dependencies
            .memoryState
            .records
            .state
            .mapState(
                scope = scope,
            ) { memory ->
                memory
                    .map { entry ->
                        Record(
                            age = entry.value,
                            content = entry.key.content,
                        )
                    }
                    .sortedBy { record ->
                        record.age.ordinal
                    }
                    .toNonEmptyListOrNull()
            }
            .stickNotNull(
                scope = scope,
            )

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}
