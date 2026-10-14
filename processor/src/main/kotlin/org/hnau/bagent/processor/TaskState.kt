package org.hnau.bagent.processor

import org.hnau.commons.gen.fold.annotations.Fold

@Fold
sealed interface TaskState {

    data object WaitingForLLM: TaskState

    data object WaitingForTools: TaskState

    data class WaitingForUser(
        val reason: UserWaitingReason,
    ) : TaskState

    data object Archived : TaskState
}