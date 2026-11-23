package org.hnau.bagent.db

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.db.utils.buildList
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.user.UserId
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import java.sql.Connection
import java.sql.PreparedStatement

class UsersStorage(
    private val dependencies: Dependencies,
    initialUsers: List<UserStorage>,
) {

    @Pipe
    interface Dependencies {

        val dbAccessor: DBAccessor

        fun user(
            userId: UserId,
        ): UserStorage.Dependencies
    }

    private val accessMutex = Mutex()

    val users: StateFlow<List<UserStorage>>
        field = initialUsers.toMutableStateFlowAsInitial()

    fun findUser(
        userId: UserId,
    ): UserStorage? = users
        .value
        .find { it.userId == userId }

    suspend fun createUser(): UserId {
        val userId = UserId.new()
        accessMutex.withLock {
            dependencies
                .dbAccessor
                .withConnection { connection ->
                    connection.insertUser(
                        userId = userId,
                    )
                }
            val userStorage = UserStorage.create(
                dependencies = dependencies.user(
                    userId = userId,
                ),
                llmConnectionConfig = null,
            )
            users.update { users ->
                users + userStorage
            }
        }
        return userId
    }

    companion object {

        suspend fun create(
            dependencies: Dependencies,
        ): UsersStorage = UsersStorage(
            dependencies = dependencies,
            initialUsers = dependencies
                .dbAccessor
                .withConnection { connection -> connection.readUsers() }
                .let { users ->
                    coroutineScope {
                        users
                            .map { (userId, llmConnectionConfig) ->
                                async {
                                    UserStorage.create(
                                        dependencies = dependencies.user(
                                            userId = userId,
                                        ),
                                        llmConnectionConfig = llmConnectionConfig,
                                    )
                                }
                            }
                            .awaitAll()
                    }
                },
        )

        private fun Connection.insertUser(
            userId: UserId,
        ) {
            prepareStatement(
                """
                INSERT INTO ${UsersDBConstants.UsersTable} (
                    ${UsersDBConstants.UserIdColumn}
                )
                VALUES (?)
                """.trimIndent()
            )
                .apply {
                    setString(1, userId.let(UserId.stringMapper.reverse))
                }
                .use(PreparedStatement::executeUpdate)
        }

        private fun Connection.readUsers(): List<KeyValue<UserId, LLMConnectionConfig?>> =
            prepareStatement(
                """
                SELECT ${UsersDBConstants.UserIdColumn},
                       ${UsersDBConstants.LLMConnectionConfigColumn}
                FROM ${UsersDBConstants.UsersTable}
                """.trimIndent()
            )
                .use { statement ->
                    statement
                        .executeQuery()
                        .use { resultSet ->
                            buildList(resultSet = resultSet) {
                                KeyValue(
                                    key = getString(UsersDBConstants.UserIdColumn)
                                        .let(UserId.stringMapper.direct),
                                    value = getString(UsersDBConstants.LLMConnectionConfigColumn)
                                        ?.let(DatabaseMappers.llmConnectionConfig.direct),
                                )
                            }
                        }
                }
    }
}
