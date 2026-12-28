package org.hnau.ouroboros.ui.server.presenter

import org.hnau.ouroboros.processor.api.attention.Attention
import org.hnau.ouroboros.processor.api.attention.fold
import org.hnau.ouroboros.ui.common.AttentionState

internal fun Attention.toAttentionState(): AttentionState = fold(
    ifMainCircleIterationError = { error, tryAgain ->
        AttentionState.MainCircleIterationError(
            error = error.message ?: "Unknown error",
            tryAgain = { tryAgain() },
        )
    },
    ifLLMConnectionIsNotConfigured = { AttentionState.LLMConnectionIsNotConfigured },
    ifMessage = { message, markAsRead ->
        AttentionState.Message(
            message = message.value.markDown,
            markAsRead = { markAsRead() },
        )
    },
)
