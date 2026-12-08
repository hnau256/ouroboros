package org.hnau.bagent.processor

import org.hnau.bagent.dialog.api.CircleConfig
import org.hnau.bagent.dialog.api.CircleStrings
import org.hnau.bagent.dialog.api.DialogTools
import org.hnau.bagent.dialog.impl.runCircle
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.memory.api.MemoryStorage

internal suspend fun runMainCircleIteration(
    memory: MemoryStorage,
    strings: CircleStrings,
    circleConfig: CircleConfig,
    tools: DialogTools,
    getLLMConnectionConfig: suspend () -> LLMConnectionConfig?,
) {
    val records = memory.getRecordsWithNew()
    runCircle(
        records = records,
        memoryStorage = memory,
        strings = strings,
        config = circleConfig,
        tools = tools,
        getLLMConnectionConfig = getLLMConnectionConfig,
    )
}
