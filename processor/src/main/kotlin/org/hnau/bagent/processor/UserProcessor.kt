package org.hnau.bagent.processor

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.hnau.bagent.db.settings.Setting
import org.hnau.bagent.db.settings.Settings
import org.hnau.bagent.db.settings.map
import org.hnau.bagent.db.settings.withDefault
import org.hnau.bagent.dialog.api.CircleConfig
import org.hnau.bagent.dialog.api.CircleStrings
import org.hnau.bagent.dialog.api.EmptyDialogTools
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.memory.api.MemoryStorage
import org.hnau.commons.kotlin.foldNullable
import kotlin.time.Duration.Companion.seconds

private val RetryDelay = 5.seconds

class UserProcessor internal constructor(
    scope: CoroutineScope,
    private val createSettings: suspend () -> Settings,
    private val createMemory: suspend (Settings) -> MemoryStorage,
    private val strings: CircleStrings,
    private val circleConfig: CircleConfig,
) {

    private val settings: Deferred<Settings> = scope.async { createSettings() }

    private val llmConnectionConfigSetting: Deferred<Setting<LLMConnectionConfig?, LLMConnectionConfig?>> =
        scope.async {
            settings.await()[LLMConnectionConfigKey]
                .map(scope, llmConnectionConfigMapper)
                .withDefault(scope) { null }
        }

    private val llmConnectionConfigState: MutableStateFlow<LLMConnectionConfig?> =
        MutableStateFlow(null)

    val llmConnectionConfig: StateFlow<LLMConnectionConfig?> = llmConnectionConfigState

    init {
        scope.initialize()
    }

    private fun CoroutineScope.initialize() {
        launch {
            val llmConnectionConfigSetting = llmConnectionConfigSetting.await()
            llmConnectionConfigState.value = llmConnectionConfigSetting.value.value
            llmConnectionConfigSetting.value.collect { config ->
                llmConnectionConfigState.value = config
            }
        }
        launch {
            val memory = createMemory(settings.await())
            keepMainCircleAlive(memory)
        }
    }

    suspend fun setLLMConnectionConfig(
        config: LLMConnectionConfig?,
    ) {
        llmConnectionConfigSetting.await().access { config to Unit }
    }

    private fun CoroutineScope.keepMainCircleAlive(
        memory: MemoryStorage,
    ) {
        launch {
            while (true) {
                llmConnectionConfig.value.foldNullable(
                    ifNull = {
                        delay(RetryDelay)
                    },
                    ifNotNull = {
                        try {
                            runMainCircleIteration(
                                memory = memory,
                                strings = strings,
                                circleConfig = circleConfig,
                                tools = EmptyDialogTools,
                                getLLMConnectionConfig = { llmConnectionConfig.value },
                            )
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Throwable) {
                            delay(RetryDelay)
                        }
                    },
                )
            }
        }
    }
}
