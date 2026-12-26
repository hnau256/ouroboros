package org.hnau.ouroboros.processor.api.attention

import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.kotlin.Timestamped
import org.hnau.ouroboros.processor.api.message.MessageToUser

@Fold
sealed interface Attention {

    data class MainCircleIterationError(
        val error: Throwable,
        val tryAgain: () -> Unit,
    ) : Attention

    data object LLMConnectionIsNotConfigured : Attention

    data class Message(
        val message: Timestamped<MessageToUser>,
        val markAsRead: suspend () -> Unit,
    ) : Attention
}