package org.hnau.ouroboros.ui.common

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.remotestate.common.RemoteFunction

@Fold
@Serializable
sealed interface AttentionState {

    @Serializable
    @SerialName("message")
    data class Message(
        val message: MarkDown,
        val markAsRead: RemoteFunction<Unit, Unit>,
    ) : AttentionState

    @Serializable
    @SerialName("llm_connection_is_not_configured")
    data object LLMConnectionIsNotConfigured : AttentionState

    @Serializable
    @SerialName("main_circle_iteration_error")
    data class MainCircleIterationError(
        val error: String,
        val tryAgain: RemoteFunction<Unit, Unit>,
    ) : AttentionState
}
