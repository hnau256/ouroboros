package org.hnau.ouroboros.ui.server.presenter

import org.hnau.ouroboros.processor.circle.MainCircle
import org.hnau.ouroboros.processor.circle.fold
import org.hnau.ouroboros.ui.common.MainCircleState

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