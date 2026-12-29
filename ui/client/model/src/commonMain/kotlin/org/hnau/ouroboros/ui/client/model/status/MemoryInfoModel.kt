package org.hnau.ouroboros.ui.client.model.status

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.ouroboros.ui.client.model.memory.MemoryOpener
import org.hnau.ouroboros.ui.common.LoggedState

class MemoryInfoModel(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val memoryOpener: MemoryOpener

        val loggedState: LoggedState
    }

    val recordsCount: StateFlow<Int> = dependencies
        .loggedState
        .memory
        .records
        .state
        .mapState(scope) { records ->
            records.size
        }

    fun openMemory() {
        dependencies.memoryOpener.openMemory()
    }
}
