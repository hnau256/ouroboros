package org.hnau.bagent.db.settings

import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.memory.MemoryState
import org.hnau.bagent.dto.user.UserId

class Settings private constructor(
    val llmConfig: Setting<LLMConnectionConfig?>,
    val memory: Setting<MemoryState>,
) {

    companion object {

        suspend fun create(
            dbAccessor: DBAccessor,
            userId: UserId,
        ): Settings = dbAccessor.withConnection { connection ->
            val row = connection.readUserSettingsRow(userId)
                ?: error("User settings row is missing for user $userId")
            Settings(
                llmConfig = ColumnSetting(
                    dbAccessor = dbAccessor,
                    userId = userId,
                    column = UserSettingsColumn.LLMConnectionConfig,
                    codec = llmConnectionConfigCodec,
                    initialRaw = row.llmConnectionConfig,
                ),
                memory = ColumnSetting(
                    dbAccessor = dbAccessor,
                    userId = userId,
                    column = UserSettingsColumn.Memory,
                    codec = memoryStateCodec,
                    initialRaw = row.memory,
                ),
            )
        }
    }
}
