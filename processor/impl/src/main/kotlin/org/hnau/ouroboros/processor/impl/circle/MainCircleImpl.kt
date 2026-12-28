package org.hnau.ouroboros.processor.impl.circle

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.db.settings.Settings
import org.hnau.ouroboros.dto.llm.LLMConnectionConfig
import org.hnau.ouroboros.processor.api.attention.Attention
import org.hnau.ouroboros.processor.api.circle.AlarmToolStrings
import org.hnau.ouroboros.processor.api.circle.CircleConfig
import org.hnau.ouroboros.processor.api.circle.MainCircle
import org.hnau.ouroboros.processor.api.circle.fold
import org.hnau.ouroboros.processor.api.user.UserPrompt
import org.hnau.ouroboros.processor.impl.async.AsyncProcessor
import org.hnau.ouroboros.processor.impl.circle.tool.AlarmTool
import org.hnau.ouroboros.processor.impl.memory.MemoryImpl
import kotlin.time.Clock
import kotlin.time.Instant

internal class MainCircleImpl(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    internal interface Dependencies {

        val clock: Clock

        val settings: Settings

        val circleConfig: CircleConfig

        val mailbox: MailboxImpl

        val strings: MainCircle.Strings

        fun alarmTool(
            strings: AlarmToolStrings,
        ): AlarmTool.Dependencies

        fun memory(): MemoryImpl.Dependencies

        fun circle(
            mailbox: MailboxImpl,
            asyncProcessor: AsyncProcessor,
            llmConnectionConfig: LLMConnectionConfig,
            mainCircleUserPrompt: UserPrompt?,
        ): MainCircleIteration.Dependencies

        fun asyncProcessor(
            memory: MemoryImpl,
        ): AsyncProcessor.Dependencies
    }

    private val memory = MemoryImpl(
        dependencies = dependencies.memory(),
    )

    private val iterationErrorBlockedBy: MutableStateFlow<Throwable?> =
        null.toMutableStateFlowAsInitial()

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
                    ),
                ),
            ),
        ),
    )

    private val state: StateFlow<MainCircle.State> = iterationErrorBlockedBy.flatMapWithScope(
        scope = scope,
    ) { scope, iterationError ->
        iterationError.foldNullable(
            ifNotNull = { error ->
                MainCircle.State.IterationError(
                    error = error,
                    tryAgain = { iterationErrorBlockedBy.value = null },
                ).toMutableStateFlowAsInitial()
            },
            ifNull = {
                launchIterations(
                    scope = scope,
                )
            },
        )
    }

    private val attentions: StateFlow<Map<Instant, Attention>> = state.mapState(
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
                },
            )
    }

    val api: MainCircle = MainCircle(
        state = state,
        memory = memory.api,
        attentions = attentions,
        asyncs = asyncProcessor.active,
    )

    private fun launchIterations(
        scope: CoroutineScope,
    ): StateFlow<MainCircle.State> {
        val result: MutableStateFlow<MainCircle.State> = MainCircle.State
            .WaitingForNewMemoryRecords
            .toMutableStateFlowAsInitial()

        scope.launch {
            while (true) {
                launchIteration(
                    onStateChanged = { newState -> result.value = newState },
                )
            }
        }

        return result
    }

    private suspend fun launchIteration(
        onStateChanged: (MainCircle.State) -> Unit,
    ) {
        onStateChanged(MainCircle.State.WaitingForLLMConfig)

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
                onStateChanged(MainCircle.State.WaitingForNewMemoryRecords)
            }
            deferredMemory.await()
        }

        val mainCircleUserPrompt = dependencies
            .settings
            .mainCircleUserPrompt
            .value
            .value

        onStateChanged(MainCircle.State.Working)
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
