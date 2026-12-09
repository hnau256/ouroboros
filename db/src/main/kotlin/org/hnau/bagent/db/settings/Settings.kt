package org.hnau.bagent.db.settings

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.memory.MemoryState
import org.hnau.bagent.dto.user.UserId
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.ifNull
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.nullable
import org.hnau.commons.kotlin.mapper.plus
import org.hnau.commons.kotlin.mapper.takeIf
import org.hnau.commons.kotlin.mapper.toMapper

class Settings private constructor(
    val llmConfig: Setting<LLMConnectionConfig?>,
    val memory: Setting<MemoryState>,
) {

    companion object {

        @Pipe
        interface Dependencies {

            val userId: UserId

            val dbAccessor: DBAccessor
        }

        suspend fun create(
            dependencies: Dependencies,
        ): Settings = dependencies
            .dbAccessor
            .withConnection { connection ->
                connection.readUserSettingsRow(dependencies.userId)
            }
            .let { valuesFromDB ->
                create(
                    userId = dependencies.userId,
                    dbAccessor = dependencies.dbAccessor,
                    valuesFromDB = valuesFromDB,
                )
            }

        fun create(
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
                memory = createSetting(
                    column = UserSettingsColumn.Memory,
                    valuesFromDB = valuesFromDB,
                    mapper = Json.toMapper(MemoryState.serializer()),
                    createDefaultValue = { MemoryState.Empty },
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

            override val value: StateFlow<T>
                field = valuesFromDB[column]
                    ?.let(mapper.direct)
                    .ifNull(createDefaultValue)
                    .toMutableStateFlowAsInitial()

            private val writeMutex = Mutex()

            override suspend fun <R> update(
                block: suspend (T) -> Pair<T, R>,
            ): R = writeMutex.withLock {
                val current = value.value
                (val new = first, val result = second) = block(current)
                writeToDB(column, mapper.reverse(new))
                result
            }
        }
    }
}
