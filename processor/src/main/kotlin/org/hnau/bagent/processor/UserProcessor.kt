package org.hnau.bagent.processor

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.hnau.bagent.db.UserStorage
import org.hnau.bagent.db.settings.Settings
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
    private val storage: UserStorage,
    private val createSettings: suspend () -> Settings,
    private val createMemory: suspend (Settings) -> MemoryStorage,
    private val strings: CircleStrings,
    private val circleConfig: CircleConfig,
) {

    private lateinit var memory: MemoryStorage

    private lateinit var settings: Settings

    val llmConnectionConfig: StateFlow<LLMConnectionConfig?>
        get() = storage.llmConnectionConfig

    init {
        scope.initialize()
    }

    private fun CoroutineScope.initialize() {
        launch {
            val createdSettings = createSettings()
            settings = createdSettings
            memory = createMemory(createdSettings)
            keepMainCircleAlive()
        }
    }

    suspend fun setLLMConnectionConfig(
        config: LLMConnectionConfig?,
    ) {
        storage.setLLMConnectionConfig(config)
    }

    private fun CoroutineScope.keepMainCircleAlive() {
        launch {
            while (true) {
                storage.llmConnectionConfig.value.foldNullable(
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
                                getLLMConnectionConfig = { storage.llmConnectionConfig.value },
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
