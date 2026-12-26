package org.hnau.ouroboros.processor.attension

import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.kotlin.Timestamped
import org.hnau.ouroboros.dto.message.MessageToUser

@Fold
sealed interface AttentionType {

    data class MainCircleIterationError(
        val error: Throwable,
        val tryAgain: () -> Unit,
    ) : AttentionType

    data object LLMConnectionIsNotConfigured : AttentionType

    data class Message(
        val message: Timestamped<MessageToUser>,
        val markAsRead: suspend () -> Unit,
    ) : AttentionType
}