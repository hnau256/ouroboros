package org.hnau.ouroboros.processor.impl.circle

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.db.settings.Settings
import org.hnau.ouroboros.dto.llm.LLMConnectionConfig
import org.hnau.ouroboros.processor.api.user.UserPrompt
import org.hnau.ouroboros.processor.impl.async.AsyncProcessor
import org.hnau.ouroboros.processor.api.attention.Attention
import org.hnau.ouroboros.processor.impl.circle.tool.AlarmTool
import org.hnau.ouroboros.processor.impl.memory.Memory
import kotlin.time.Clock
import kotlin.time.Instant

class MainCircle internal constructor(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val clock: Clock

        val settings: Settings

        val circleConfig: CircleConfig

        val mailbox: Mailbox

        val strings: Strings

        fun alarmTool(
            strings: AlarmTool.Strings,
        ): AlarmTool.Dependencies

        fun memory(): Memory.Dependencies

        fun circle(
            mailbox: Mailbox,
            asyncProcessor: AsyncProcessor,
            llmConnectionConfig: LLMConnectionConfig,
            mainCircleUserPrompt: UserPrompt?,
        ): MainCircleIteration.Dependencies

        fun asyncProcessor(
            memory: Memory,
        ): AsyncProcessor.Dependencies
    }

    data class Strings(
        internal val alarmTool: AlarmTool.Strings = AlarmTool.Strings(),
    )

    @Fold
    sealed interface State {

        data object WaitingForLLMConfig : State

        data object WaitingForNewMemoryRecords : State

        data object Working : State

        data class IterationError(
            val error: Throwable,
            val tryAgain: () -> Unit,
        ) : State
    }

    private val iterationErrorBlockedBy: MutableStateFlow<Throwable?> =
        null.toMutableStateFlowAsInitial()

    val memory = Memory(
        scope = scope,
        dependencies = dependencies.memory(),
    )

    private val asyncProcessor = AsyncProcessor(
        scope = scope,
        dependencies = dependencies.asyncProcessor(
            memory = memory,
        ),
        asyncToolInfos = listOf(
            KeyValue(
                key = AlarmTool.id,
                value = AlarmTool.createAsync(
                    dependencies = dependencies.alarmTool(
                        strings = dependencies.strings.alarmTool,
                    )
                ),
            )
        ),
    )

    val state: StateFlow<State> = iterationErrorBlockedBy.flatMapWithScope(
        scope = scope,
    ) { scope, iterationError ->
        iterationError.foldNullable(
            ifNotNull = { error ->
                State.IterationError(
                    error = error,
                    tryAgain = { iterationErrorBlockedBy.value = null },
                ).toMutableStateFlowAsInitial()
            },
            ifNull = {
                launchIterations(
                    scope = scope,
                )
            }
        )
    }

    val attentions: StateFlow<Map<Instant, Attention>> = state.mapState(
        scope = scope,
    ) { state ->
        state
            .fold(
                ifWorking = { null },
                ifWaitingForNewMemoryRecords = { null },
                ifIterationError = Attention::MainCircleIterationError,
                ifWaitingForLLMConfig = { Attention.LLMConnectionIsNotConfigured },
            )
            .foldNullable(
                ifNull = { emptyMap() },
                ifNotNull = { error ->
                    mapOf(
                        dependencies.clock.now() to error,
                    )
                }
            )
    }

    private fun launchIterations(
        scope: CoroutineScope,
    ): StateFlow<State> {
        val result: MutableStateFlow<State> = State
            .WaitingForNewMemoryRecords
            .toMutableStateFlowAsInitial()

        scope.launch {

            while (true) {
                launchIteration(
                    onStateChanged = { newState -> result.value = newState }
                )
            }
        }

        return result
    }

    private suspend fun launchIteration(
        onStateChanged: (State) -> Unit,
    ) {
        onStateChanged(State.WaitingForLLMConfig)

        val llmConnectionConfig = dependencies
            .settings
            .llmConnectionConfig
            .value
            .filterNotNull()
            .first()

        val initialMemoryState = coroutineScope {
            val deferredMemory = memory.awaitStateWithNewRecords(
                scope = this,
            )
            if (!deferredMemory.isCompleted) {
                onStateChanged(State.WaitingForNewMemoryRecords)
            }
            deferredMemory.await()
        }

        val mainCircleUserPrompt = dependencies
            .settings
            .mainCircleUserPrompt
            .value
            .value

        onStateChanged(State.Working)
        MainCircleIteration
            .launch(
                initialMemoryState = initialMemoryState,
                dependencies = dependencies.circle(
                    mailbox = dependencies.mailbox,
                    asyncProcessor = asyncProcessor,
                    llmConnectionConfig = llmConnectionConfig,
                    mainCircleUserPrompt = mainCircleUserPrompt,
                ),
                updateMemory = memory::update,
            )
            .onFailure { error ->
                iterationErrorBlockedBy.value = error
            }
    }
}





