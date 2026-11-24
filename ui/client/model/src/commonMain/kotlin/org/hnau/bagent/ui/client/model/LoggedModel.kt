package org.hnau.bagent.ui.client.model

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.bagent.ui.common.LoggedState
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.actionOrInProgressIfExecuting
import org.hnau.remotestate.invoke

class LoggedModel(
    scope: CoroutineScope,
    private val state: LoggedState,
) {

    val logout: StateFlow<ActionOrElse<Unit, CancelOrInProgress.InProgress>> =
        actionOrInProgressIfExecuting(scope) {
            try {
                state.logout()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
            }
        }
}
