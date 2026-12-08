package org.hnau.bagent.dialog.impl

import ai.koog.agents.core.agent.AIAgent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.hnau.bagent.dialog.api.ActiveDialogProcessor

internal class KoogDialog(
    private val agent: AIAgent<String, String>,
    private val sessionId: String,
) : ActiveDialogProcessor {

    private val mutex = Mutex()

    private val stateFlow = MutableStateFlow<ActiveDialogProcessor.State>(
        ActiveDialogProcessor.State.Idle,
    )

    override val state: StateFlow<ActiveDialogProcessor.State> = stateFlow.asStateFlow()

    override suspend fun send(
        input: String,
    ) {
        mutex.withLock {
            stateFlow.value = ActiveDialogProcessor.State.Running
            try {
                agent.run(
                    agentInput = input,
                    sessionId = sessionId,
                )
                stateFlow.value = ActiveDialogProcessor.State.Idle
            } catch (error: CancellationException) {
                stateFlow.value = ActiveDialogProcessor.State.Idle
                throw error
            } catch (error: Throwable) {
                stateFlow.value = ActiveDialogProcessor.State.Failed(
                    message = error.message ?: "Dialog execution failed",
                    retry = { send(input) },
                )
            }
        }
    }
}
