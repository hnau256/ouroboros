package org.hnau.bagent.dialog.api

import kotlinx.coroutines.flow.StateFlow

interface ActiveDialogProcessor {

    val state: StateFlow<State>

    suspend fun send(
        input: String,
    )

    sealed interface State {

        data object Idle : State

        data object Running : State

        data class Failed(
            val message: String,
            val retry: suspend () -> Unit,
        ) : State
    }
}
