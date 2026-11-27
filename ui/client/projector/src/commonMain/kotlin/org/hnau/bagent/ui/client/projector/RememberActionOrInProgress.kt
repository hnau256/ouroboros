package org.hnau.bagent.ui.client.projector

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress

@Composable
internal fun rememberActionOrInProgress(
    operation: suspend () -> Unit,
): ActionOrElse<Unit, CancelOrInProgress.InProgress> {
    val scope = rememberCoroutineScope()
    val currentOperation by rememberUpdatedState(operation)
    var inProgress by remember { mutableStateOf(false) }
    return when (inProgress) {
        true -> ActionOrElse.Else(CancelOrInProgress.InProgress)
        false -> ActionOrElse.Action {
            scope.launch {
                inProgress = true
                try {
                    currentOperation()
                } finally {
                    inProgress = false
                }
            }
        }
    }
}
