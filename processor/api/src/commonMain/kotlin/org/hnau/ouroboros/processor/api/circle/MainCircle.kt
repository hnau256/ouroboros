package org.hnau.ouroboros.processor.api.circle

import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.ouroboros.processor.api.async.AsyncInfo
import org.hnau.ouroboros.processor.api.async.AsyncLaunchId
import org.hnau.ouroboros.processor.api.attention.Attention
import org.hnau.ouroboros.processor.api.memory.Memory
import kotlin.time.Instant

data class MainCircle(
    val state: StateFlow<State>,
    val memory: Memory,
    val eventsQueue: EventsQueue,
    val attentions: StateFlow<Map<Instant, Attention>>,
    val asyncs: StateFlow<Map<AsyncLaunchId, AsyncInfo>>,
) {

    data class Strings(
        val alarmTool: AlarmToolStrings = AlarmToolStrings(),
    )

    @Fold
    sealed interface State {

        data object WaitingForLLMConfig : State

        data object WaitingForNewEvents : State

        data object Working : State

        data class IterationError(
            val error: Throwable,
            val tryAgain: () -> Unit,
        ) : State
    }

    companion object
}
