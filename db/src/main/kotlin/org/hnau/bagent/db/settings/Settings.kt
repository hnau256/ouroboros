package org.hnau.bagent.db.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.hnau.bagent.db.DatabaseMappers
import org.hnau.bagent.db.readUsersWithSettings
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.memory.MemoryRecord
import org.hnau.bagent.dto.memory.MemoryRecordAgeValues
import org.hnau.bagent.dto.user.UserId
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.ifNull
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.nullable
import org.hnau.commons.kotlin.mapper.plus
import org.hnau.commons.kotlin.mapper.takeIf
import org.hnau.commons.kotlin.mapper.toMapper
import kotlin.time.Instant

class Settings private constructor(
    val llmConfig: Setting<LLMConnectionConfig?>,
    val memory: Setting<MemoryRecordAgeValues<List<MemoryRecord>>>,
    val lastReadMessageTimestamp: Setting<Instant?>,
) {

    companion object {

        @Pipe
        interface Dependencies {

            val userId: UserId

            val dbAccessor: DBAccessor
        }

        suspend fun create(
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
                llmConfig = createSetting(
                    column = UserSettingsColumn.LLMConnectionConfig,
                    valuesFromDB = valuesFromDB,
                    mapper = Mapper.takeIf(
                        predicate = String::isNotEmpty,
                        restore = { "" }
                    ) + Json.toMapper(LLMConnectionConfig.serializer()).nullable,
                    createDefaultValue = { null },
                    writeToDB = writeToDB,
                ),
                //MemoryRecordAgeValues<List<MemoryRecord>>
                memory = createSetting(
                    column = UserSettingsColumn.Memory,
                    valuesFromDB = valuesFromDB,
                    mapper = Json.toMapper(
                        serializer = MemoryRecordAgeValues.serializer(
                            typeSerial0 = ListSerializer(
                                elementSerializer = MemoryRecord.serializer(),
                            )
                        )
                    ),
                    createDefaultValue = { MemoryRecordAgeValues.create { emptyList() } },
                    writeToDB = writeToDB,
                ),
                lastReadMessageTimestamp = createSetting(
                    column = UserSettingsColumn.LastReadMessageTimestamp,
                    valuesFromDB = valuesFromDB,
                    mapper = Mapper.takeIf(
                        predicate = String::isNotEmpty,
                        restore = { "" },
                    ) + Mapper.nullable(
                        Mapper<String, Long>(
                            direct = String::toLong,
                            reverse = { long -> long.toString() },
                        ) + DatabaseMappers.instant,
                    ),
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
