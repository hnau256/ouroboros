package org.hnau.ouroboros.processor.circle

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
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
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.db.settings.Settings
import org.hnau.ouroboros.dto.llm.LLMConnectionConfig
import org.hnau.ouroboros.processor.async.AsyncProcessor
import org.hnau.ouroboros.processor.circle.tool.AlarmTool
import org.hnau.ouroboros.processor.memory.Memory

class MainCircle(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val settings: Settings

        val circleConfig: CircleConfig

        val mailbox: Mailbox

        fun memory(): Memory.Dependencies

        fun circle(
            mailbox: Mailbox,
            asyncProcessor: AsyncProcessor,
            llmConnectionConfig: LLMConnectionConfig,
        ): MainCircleIteration.Dependencies

        fun asyncProcessor(
            memory: Memory,
        ): AsyncProcessor.Dependencies
    }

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
                value = AlarmTool.createAsync(),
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
        coroutineScope {
            onStateChanged(State.WaitingForLLMConfig)

            val llmConnectionConfig = dependencies
                .settings
                .llmConnectionConfig
                .value
                .filterNotNull()
                .first()

            val deferredMemory = async {
                memory
                    .awaitStateWithNewRecords()
            }

            //TODO Идея в том, что если в памяти сразу есть новые значения, то не нужно onStateChanged(State.WaitingForNewMemoryRecords).
            //TODO Если это так не работает, нужно сделать что бы раблтало
            val initialMemoryState = deferredMemory
                .isCompleted
                .foldBoolean(
                    ifTrue = { deferredMemory.getCompleted() },
                    ifFalse = {
                        onStateChanged(State.WaitingForNewMemoryRecords)
                        deferredMemory.await()
                    }
                )

            onStateChanged(State.Working)
            MainCircleIteration
                .launch(
                    initialMemoryState = initialMemoryState,
                    dependencies = dependencies.circle(
                        mailbox = dependencies.mailbox,
                        asyncProcessor = asyncProcessor,
                        llmConnectionConfig = llmConnectionConfig,
                    ),
                    updateMemory = memory::update,
                )
                .onFailure { error ->
                    iterationErrorBlockedBy.value = error
                }
        }
    }
}





