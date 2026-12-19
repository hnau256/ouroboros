package org.hnau.ouroboros.ui.common

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.remotestate.common.RemoteFunction

@Fold
@Serializable
sealed interface MainCircleState {

    @Serializable
    @SerialName("waiting_for_llm_config")
    data object WaitingForLLMConfig : MainCircleState

    @Serializable
    @SerialName("waiting_for_new_memory_records")
    data object WaitingForNewMemoryRecords : MainCircleState

    @Serializable
    @SerialName("working")
    data object Working : MainCircleState

    @Serializable
    @SerialName("iteraton_error")
    data class IterationError(
        val error: String,
        val tryAgain: RemoteFunction<Unit, Unit>,
    ) : MainCircleState
}