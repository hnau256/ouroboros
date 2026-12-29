package org.hnau.ouroboros.processor.impl.memory

import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.db.settings.Setting
import org.hnau.ouroboros.db.settings.Settings
import org.hnau.ouroboros.processor.api.memory.Memory
import org.hnau.ouroboros.processor.api.memory.MemoryRecord

internal class MemoryImpl(
    private val dependencies: Dependencies,
) {

    @Pipe
    internal interface Dependencies {

        val settings: Settings
    }

    private val setting: Setting<List<MemoryRecord>>
        get() = dependencies.settings.memory

    val api: Memory = Memory(
        records = setting.value,
    )

    internal val records: List<MemoryRecord>
        get() = setting.value.value

    internal suspend fun update(
        records: List<MemoryRecord>,
    ) {
        setting.update { _ -> records to Unit }
    }
}