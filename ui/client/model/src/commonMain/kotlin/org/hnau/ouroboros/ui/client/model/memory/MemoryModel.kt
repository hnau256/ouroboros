package org.hnau.ouroboros.ui.client.model.memory

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.ouroboros.dto.memory.MemoryRecordAge
import org.hnau.ouroboros.ui.common.LoggedState

class MemoryModel(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val loggedState: LoggedState
    }

    data class Record(
        val age: MemoryRecordAge,
        val content: String,
    )

    val records: StateFlow<List<Record>> = dependencies
        .loggedState
        .memory
        .records
        .state
        .mapState(scope) { memory ->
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
        }

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}
