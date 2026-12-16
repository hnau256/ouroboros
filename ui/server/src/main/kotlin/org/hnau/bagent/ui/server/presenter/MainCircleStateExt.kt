package org.hnau.bagent.ui.server.presenter

import org.hnau.bagent.processor.circle.MainCircle
import org.hnau.bagent.processor.circle.fold
import org.hnau.bagent.ui.common.MainCircleState

fun MainCircle.State.toMainCircleState(): MainCircleState = fold(
    ifIterationError = { error, tryAgain ->
        MainCircleState.IterationError(
            error = error.message ?: "Unknown error",
            tryAgain = { tryAgain() },
        )
    },
    ifWaitingForLLMConfig = { MainCircleState.WaitingForLLMConfig },
    ifWaitingForNewMemoryRecords = { MainCircleState.WaitingForNewMemoryRecords },
    ifWorking = { MainCircleState.Working }
)