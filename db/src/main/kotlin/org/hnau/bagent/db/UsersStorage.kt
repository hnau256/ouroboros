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
import org.hnau.bagent.dto.user.UserId
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import java.sql.Connection
import java.sql.PreparedStatement
import kotlin.use

class UsersStorage(
    private val dbAccessor: DBAccessor,
    initialUsers: List<UserStorage>,
) {

    private val accessMutex = Mutex()

    val users: StateFlow<List<UserStorage>>
        field = initialUsers.toMutableStateFlowAsInitial()

    suspend fun createUser(): UserId {
        val userId = UserId.new()
        accessMutex.withLock {
            dbAccessor.withConnection { connection ->
                connection.insertUser(
                    userId = userId,
                )
            }
            users.update { users ->
                users + UserStorage.create(
                    dbAccessor = dbAccessor,
                    userId = userId,
                )
            }
        }
        return userId
    }

    companion object {

        suspend fun create(
            dbAccessor: DBAccessor,
        ): UsersStorage = UsersStorage(
            dbAccessor = dbAccessor,
            initialUsers = dbAccessor.withConnection { connection ->
                connection.readUserIds()
            }.let { userIds ->
                coroutineScope {
                    userIds
                        .map { userId ->
                            async {
                                UserStorage.create(
                                    dbAccessor = dbAccessor,
                                    userId = userId,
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

        private fun Connection.readUserIds(): List<UserId> = prepareStatement(
            """
            SELECT ${UsersDBConstants.UserIdColumn}
            FROM ${UsersDBConstants.UsersTable}
            """.trimIndent()
        )
            .use { statement ->
                statement
                    .executeQuery()
                    .use { resultSet ->
                        buildList(resultSet = resultSet) {
                            getString(UsersDBConstants.UserIdColumn)
                                .let(UserId.stringMapper.direct)
                        }
                    }
            }
    }
}
