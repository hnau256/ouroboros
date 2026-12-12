package org.hnau.bagent.processor.circle

import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.hnau.bagent.db.settings.Settings
import org.hnau.bagent.dto.llm.LLMConnectionConfig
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
    }

    data class Strings(
        val circle: MainCircleIteration.Strings = MainCircleIteration.Strings(),
    )

    suspend fun launch(
        dependencies: Dependencies,
    ): Nothing {

        val memory = Memory(
            dependencies = dependencies.memory(),
        )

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
