package org.hnau.bagent.db

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.user.UserId
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import java.sql.Connection
import java.sql.PreparedStatement

class UserStorage(
    private val dependencies: Dependencies,
    initialLLMConnectionConfig: LLMConnectionConfig?,
    val tasks: TasksStorage,
) {

    @Pipe
    interface Dependencies {

        val userId: UserId

        val dbAccessor: DBAccessor

        fun tasks(): TasksStorage.Dependencies
    }

    val userId: UserId
        get() = dependencies.userId

    val llmConnectionConfig: StateFlow<LLMConnectionConfig?>
        field = initialLLMConnectionConfig.toMutableStateFlowAsInitial()

    suspend fun setLLMConnectionConfig(
        config: LLMConnectionConfig?,
    ) {
        dependencies.dbAccessor.withConnection { connection ->
            connection.saveLLMConnectionConfig(
                userId = dependencies.userId,
                config = config,
            )
        }
        llmConnectionConfig.update { config }
    }

    companion object {

        suspend fun create(
            dependencies: Dependencies,
            llmConnectionConfig: LLMConnectionConfig?,
        ): UserStorage = UserStorage(
            dependencies = dependencies,
            initialLLMConnectionConfig = llmConnectionConfig,
            tasks = TasksStorage.create(
                dependencies = dependencies.tasks(),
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
