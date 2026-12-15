package org.hnau.bagent.processor.circle

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.hnau.bagent.db.settings.Settings
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.processor.async.AsyncProcessor
import org.hnau.bagent.processor.circle.tool.AlarmTool
import org.hnau.bagent.processor.memory.Memory
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue

class MainCircle(
    scope: CoroutineScope,
    dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val settings: Settings

        val circleConfig: CircleConfig

        val mailbox: Mailbox

        fun memory(): Memory.Dependencies

        fun circle(
            mailbox: Mailbox,
            memory: Memory,
            asyncProcessor: AsyncProcessor,
            llmConnectionConfig: LLMConnectionConfig,
        ): MainCircleIteration.Dependencies

        fun asyncProcessor(
            memory: Memory,
        ): AsyncProcessor.Dependencies
    }

    val memory = Memory(
        dependencies = dependencies.memory(),
    )

    init {

        val asyncProcessor = AsyncProcessor(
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
                        mailbox = dependencies.mailbox,
                        memory = memory,
                        asyncProcessor = asyncProcessor,
                        llmConnectionConfig = llmConnectionConfig,
                    )
                )
            }
        }
    }
}
