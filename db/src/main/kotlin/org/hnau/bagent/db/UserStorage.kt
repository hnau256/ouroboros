package org.hnau.bagent.db

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.user.UserId
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import java.sql.Connection
import java.sql.PreparedStatement
import kotlin.use

class UserStorage(
    private val dbAccessor: DBAccessor,
    val userId: UserId,
    initialLLMConnectionConfig: LLMConnectionConfig?,
    val tasks: TasksStorage,
) {

    val llmConnectionConfig: StateFlow<LLMConnectionConfig?>
        field = initialLLMConnectionConfig.toMutableStateFlowAsInitial()

    suspend fun setLLMConnectionConfig(
        config: LLMConnectionConfig?,
    ) {
        dbAccessor.withConnection { connection ->
            connection.saveLLMConnectionConfig(
                userId = userId,
                config = config,
            )
        }
        llmConnectionConfig.update { config }
    }

    companion object {

        suspend fun create(
            dbAccessor: DBAccessor,
            userId: UserId,
            llmConnectionConfig: LLMConnectionConfig?,
        ): UserStorage = UserStorage(
            dbAccessor = dbAccessor,
            userId = userId,
            initialLLMConnectionConfig = llmConnectionConfig,
            tasks = TasksStorage.create(
                dbAccessor = dbAccessor,
                userId = userId,
            ),
        )
    }
}

internal fun Connection.saveLLMConnectionConfig(
    userId: UserId,
    config: LLMConnectionConfig?,
) {
    prepareStatement(
        """
        UPDATE ${UsersDBConstants.UsersTable}
            SET ${UsersDBConstants.LLMConnectionConfigColumn} = ?
        WHERE ${UsersDBConstants.UserIdColumn} = ?
        """.trimIndent()
    )
        .apply {
            setString(1, config?.let(DatabaseMappers.llmConnectionConfig.reverse))
            setString(2, userId.let(UserId.stringMapper.reverse))
        }
        .use(PreparedStatement::executeUpdate)
}
