package org.hnau.bagent.dto

import org.hnau.commons.gen.fold.annotations.Fold

@Fold
sealed interface MainCircleState {

    data object WaitingForLLMConfig : MainCircleState

    data object WaitingForNewMemoryRecords : MainCircleState

    data object Working : MainCircleState

    data class IterationError(
        val error: Throwable,
        val tryAgain: () -> Unit,
    ) : MainCircleState
}