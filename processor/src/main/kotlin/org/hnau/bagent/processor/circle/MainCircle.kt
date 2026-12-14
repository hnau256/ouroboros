package org.hnau.bagent.processor.circle

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.hnau.bagent.db.settings.Settings
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.memory.MemoryRecord
import org.hnau.bagent.dto.memory.MemoryUpdate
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

        val strings: Strings

        val mailbox: Mailbox

        fun memory(): Memory.Dependencies

        fun circle(
            mailbox: Mailbox,
            memory: Memory,
            asyncProcessor: AsyncProcessor,
            llmConnectionConfig: LLMConnectionConfig,
            strings: MainCircleIteration.Strings,
        ): MainCircleIteration.Dependencies

        fun asyncProcessor(
            memory: Memory,
            strings: AsyncProcessor.Strings,
        ): AsyncProcessor.Dependencies

        fun alarmTool(
            strings: AlarmTool.Strings,
        ): AlarmTool.Dependencies
    }

    data class Strings(
        val circle: MainCircleIteration.Strings = MainCircleIteration.Strings(),
        val asyncProcessor: AsyncProcessor.Strings = AsyncProcessor.Strings(),
        val alarmToolStrings: AlarmTool.Strings = AlarmTool.Strings(),
    )

    private val memory = Memory(
        dependencies = dependencies.memory(),
    )

    suspend fun addRecordToMemory(
        record: MemoryRecord,
    ) {
        memory.update(
            updates = listOf(
                MemoryUpdate.Add(
                    record,
                )
            ),
            readUpTo = null,
        )
    }

    init {

        val asyncProcessor = AsyncProcessor(
            scope = scope,
            dependencies = dependencies.asyncProcessor(
                memory = memory,
                strings = dependencies.strings.asyncProcessor,
            ),
            asyncToolInfos = listOf(
                KeyValue(
                    key = AlarmTool.id,
                    value = AlarmTool.createAsync(
                        dependencies = dependencies.alarmTool(
                            strings = dependencies.strings.alarmToolStrings,
                        ),
                    ),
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
                        strings = dependencies.strings.circle,
                    )
                )
            }
        }
    }
}
