package org.hnau.ouroboros.db.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.json.Json
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.ifNull
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.nullable
import org.hnau.commons.kotlin.mapper.plus
import org.hnau.commons.kotlin.mapper.takeIf
import org.hnau.commons.kotlin.mapper.toMapper
import org.hnau.ouroboros.db.readUsersWithSettings
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.dto.asciikey.AsciiKey
import org.hnau.ouroboros.dto.llm.LLMConnectionConfig
import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.processor.api.memory.MemoryRecord
import org.hnau.ouroboros.processor.api.memory.MemoryRecordId
import org.hnau.ouroboros.processor.api.user.UserPrompt

class Settings private constructor(
    val llmConnectionConfig: Setting<LLMConnectionConfig?>,
    val mainCircleUserPrompt: Setting<UserPrompt?>,
    val memory: Setting<Map<MemoryRecordId, MemoryRecord>>,
    val lastAsciiKey: Setting<AsciiKey?>,
) {

    companion object {

        @Pipe
        internal interface Dependencies {

            val userId: UserId

            val dbAccessor: DBAccessor
        }

        internal suspend fun create(
            dependencies: Dependencies,
        ): Settings = create(
            userId = dependencies.userId,
            dbAccessor = dependencies.dbAccessor,
        )

        suspend fun create(
            userId: UserId,
            dbAccessor: DBAccessor,
        ): Settings = dbAccessor
            .withConnection { connection ->
                connection.readUserSettingsRow(userId)
            }
            .let { valuesFromDB ->
                create(
                    userId = userId,
                    dbAccessor = dbAccessor,
                    valuesFromDB = valuesFromDB,
                )
            }

        suspend fun createAll(
            dbAccessor: DBAccessor,
        ): Map<UserId, Settings> = dbAccessor
            .withConnection { connection ->
                connection.readUsersWithSettings()
            }
            .associate { userWithSettings ->
                userWithSettings.userId to create(
                    userId = userWithSettings.userId,
                    dbAccessor = dbAccessor,
                    valuesFromDB = userWithSettings.settingsValues,
                )
            }

        private fun create(
            userId: UserId,
            dbAccessor: DBAccessor,
            valuesFromDB: UserSettingsColumnValues<String?>,
        ): Settings {
            val writeToDB: suspend (UserSettingsColumn, String) -> Unit = { column, value ->
                dbAccessor
                    .withConnection { connection ->
                        connection.updateUserSetting(
                            userId = userId,
                            column = column,
                            value = value,
                        )
                    }
            }

            return Settings(
                llmConnectionConfig = createSetting(
                    column = UserSettingsColumn.LLMConnectionConfig,
                    valuesFromDB = valuesFromDB,
                    mapper = Mapper.takeIf(
                        predicate = String::isNotEmpty,
                        restore = { "" }
                    ) + Json.toMapper(LLMConnectionConfig.serializer()).nullable,
                    createDefaultValue = { null },
                    writeToDB = writeToDB,
                ),
                mainCircleUserPrompt = createSetting(
                    column = UserSettingsColumn.MainCircleUserPrompt,
                    valuesFromDB = valuesFromDB,
                    mapper = Mapper.takeIf(
                        predicate = String::isNotEmpty,
                        restore = { "" },
                    ) + UserPrompt.stringMapper.nullable,
                    createDefaultValue = { null },
                    writeToDB = writeToDB,
                ),
                memory = createSetting(
                    column = UserSettingsColumn.Memory,
                    valuesFromDB = valuesFromDB,
                    mapper = Json.toMapper(
                        serializer = MapSerializer(
                            keySerializer = MemoryRecordId.serializer(),
                            valueSerializer = MemoryRecord.serializer(),
                        )
                    ),
                    createDefaultValue = { emptyMap() },
                    writeToDB = writeToDB,
                ),
                lastAsciiKey = createSetting(
                    column = UserSettingsColumn.LastAsciiKey,
                    valuesFromDB = valuesFromDB,
                    mapper = Mapper.takeIf(
                        predicate = String::isNotEmpty,
                        restore = { "" },
                    ) + AsciiKey.stringMapper.nullable,
                    createDefaultValue = { null },
                    writeToDB = writeToDB,
                ),
            )
        }


        private inline fun <T> createSetting(
            column: UserSettingsColumn,
            valuesFromDB: UserSettingsColumnValues<String?>,
            mapper: Mapper<String, T>,
            crossinline createDefaultValue: () -> T,
            crossinline writeToDB: suspend (UserSettingsColumn, String) -> Unit,
        ): Setting<T> = object : Setting<T> {

            private val state: MutableStateFlow<T> = valuesFromDB[column]
                ?.let(mapper.direct)
                .ifNull(createDefaultValue)
                .toMutableStateFlowAsInitial()

            override val value: StateFlow<T>
                get() = state

            private val writeMutex = Mutex()

            override suspend fun <R> update(
                block: suspend (T) -> Pair<T, R>,
            ): R = writeMutex.withLock {
                (val new = first, val result = second) = block(state.value)
                writeToDB(column, mapper.reverse(new))
                state.value = new
                result
            }
        }
    }
}
