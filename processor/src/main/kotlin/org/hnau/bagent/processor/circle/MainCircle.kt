package org.hnau.bagent.processor.circle

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.hnau.bagent.db.settings.Settings
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.processor.circle.async.AsyncRegistry
import org.hnau.bagent.processor.memory.Memory
import org.hnau.commons.gen.pipe.annotations.Pipe

data object MainCircle {

    @Pipe
    interface Dependencies {

        val settings: Settings

        val circleConfig: CircleConfig

        val strings: Strings

        fun memory(): Memory.Dependencies

        fun circle(
            memory: Memory,
            llmConnectionConfig: LLMConnectionConfig,
            strings: MainCircleIteration.Strings,
        ): MainCircleIteration.Dependencies

        fun asyncRegistry(): AsyncRegistry.Dependencies
    }

    data class Strings(
        val circle: MainCircleIteration.Strings = MainCircleIteration.Strings(),
    )

    fun launch(
        scope: CoroutineScope,
        dependencies: Dependencies,
    ) {

        val memory = Memory(
            dependencies = dependencies.memory(),
        )

        val asyncRegistry = AsyncRegistry(
            scope = scope,
            dependencies = dependencies.asyncRegistry(),
            onAsyncCompleted = { description, result ->
                TODO("Add result to memory")
            }
        )

        scope.launch {

            while (true) {

                val llmConnectionConfig = dependencies
                    .settings
                    .llmConfig
                    .value
                    .filterNotNull()
                    .first()

                MainCircleIteration.launch(
                    dependencies = dependencies.circle(
                        memory = memory,
                        llmConnectionConfig = llmConnectionConfig,
                        strings = dependencies.strings.circle,
                    )
                )
            }
        }
    }
}
