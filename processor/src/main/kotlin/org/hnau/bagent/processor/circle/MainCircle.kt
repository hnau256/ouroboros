package org.hnau.bagent.processor.circle

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.hnau.bagent.db.settings.Settings
import org.hnau.bagent.dto.MainCircleState
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.processor.async.AsyncProcessor
import org.hnau.bagent.processor.circle.tool.AlarmTool
import org.hnau.bagent.processor.memory.Memory
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.foldNullable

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

    val state: StateFlow<MainCircleState> = iterationErrorBlockedBy.flatMapWithScope(
        scope = scope,
    ) { scope, iterationError ->
        iterationError.foldNullable(
            ifNotNull = { error ->
                MainCircleState.IterationError(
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
    ): StateFlow<MainCircleState> {
        val result: MutableStateFlow<MainCircleState> = MainCircleState
            .WaitingForNewMemoryRecords
            .toMutableStateFlowAsInitial()

        scope.launch {

            result.value = MainCircleState.WaitingForLLMConfig
            val llmConfig = dependencies
                .settings
                .llmConfig
                .value
                .filterNotNull()
                .first()

            result.value = MainCircleState.WaitingForNewMemoryRecords
            val initialMemoryState = memory
                .awaitStateWithNewRecords()

            result.value = MainCircleState.Working
            try {
                MainCircleIteration.launch(
                    initialMemoryState = initialMemoryState,
                    dependencies = dependencies.circle(
                        mailbox = dependencies.mailbox,
                        asyncProcessor = asyncProcessor,
                        llmConnectionConfig = llmConfig,
                    ),
                    updateMemory = memory::update,
                )
            } catch (ex: CancellationException) {
                throw ex
            } catch (th: Throwable) {
                iterationErrorBlockedBy.value = th
            }
        }

        return result
    }
}



