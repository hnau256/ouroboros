package org.hnau.bagent.db

import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.db.utils.buildList
import org.hnau.bagent.dto.user.UserId
import org.hnau.commons.gen.pipe.annotations.Pipe
import java.sql.Connection
import java.sql.PreparedStatement
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

class SessionsStorage private constructor(
    private val dependencies: Dependencies,
    initialSessions: Map<SessionTokenHash, UserId>,
) {

    @Pipe
    interface Dependencies {

        val dbAccessor: DBAccessor

        val sessionLifetime: Duration
    }

    private val userIdsByTokenHash: MutableMap<SessionTokenHash, UserId> =
        ConcurrentHashMap(initialSessions)

    fun find(
        tokenHash: SessionTokenHash,
    ): UserId? = userIdsByTokenHash[tokenHash]

    suspend fun create(
        tokenHash: SessionTokenHash,
        userId: UserId,
    ) {
        dependencies.dbAccessor.withConnection { connection ->
            connection.insertSession(
                tokenHash = tokenHash,
                userId = userId,
                createdAt = Clock.System.now(),
            )
        }
        userIdsByTokenHash[tokenHash] = userId
    }

    suspend fun delete(
        tokenHash: SessionTokenHash,
    ) {
        dependencies.dbAccessor.withConnection { connection ->
            connection.deleteSession(
                tokenHash = tokenHash,
            )
        }
        userIdsByTokenHash.remove(tokenHash)
    }

    companion object {

        suspend fun create(
            dependencies: Dependencies,
        ): SessionsStorage = SessionsStorage(
            dependencies = dependencies,
            initialSessions = dependencies
                .dbAccessor
                .withConnection { connection ->
                    connection.deleteSessionsCreatedBefore(
                        instant = Clock.System.now() - dependencies.sessionLifetime,
                    )
                    connection.readSessions()
                },
        )

        private fun Connection.readSessions(): Map<SessionTokenHash, UserId> = prepareStatement(
            """
            SELECT ${AuthDBConstants.TokenHashColumn},
                   ${AuthDBConstants.UserIdColumn}
            FROM ${AuthDBConstants.SessionsTable}
            """.trimIndent()
        )
            .use { statement ->
                statement
                    .executeQuery()
                    .use { resultSet ->
                        buildList(resultSet = resultSet) {
                            getString(AuthDBConstants.TokenHashColumn)
                                .let(SessionTokenHash.stringMapper.direct) to getString(AuthDBConstants.UserIdColumn)
                                .let(UserId.stringMapper.direct)
                        }
                    }
            }
            .toMap()

        private fun Connection.insertSession(
            tokenHash: SessionTokenHash,
            userId: UserId,
            createdAt: Instant,
        ) {
            prepareStatement(
                """
                INSERT OR REPLACE INTO ${AuthDBConstants.SessionsTable} (
                    ${AuthDBConstants.TokenHashColumn},
                    ${AuthDBConstants.UserIdColumn},
                    ${AuthDBConstants.CreatedAtColumn}
                )
                VALUES (?, ?, ?)
                """.trimIndent()
            )
                .apply {
                    setString(1, tokenHash.let(SessionTokenHash.stringMapper.reverse))
                    setString(2, userId.let(UserId.stringMapper.reverse))
                    setLong(3, createdAt.let(DatabaseMappers.instant.reverse))
                }
                .use(PreparedStatement::executeUpdate)
        }

        private fun Connection.deleteSession(
            tokenHash: SessionTokenHash,
        ) {
            prepareStatement(
                """
                DELETE FROM ${AuthDBConstants.SessionsTable}
                WHERE ${AuthDBConstants.TokenHashColumn} = ?
                """.trimIndent()
            )
                .apply {
                    setString(1, tokenHash.let(SessionTokenHash.stringMapper.reverse))
                }
                .use(PreparedStatement::executeUpdate)
        }

        private fun Connection.deleteSessionsCreatedBefore(
            instant: Instant,
        ) {
            prepareStatement(
                """
                DELETE FROM ${AuthDBConstants.SessionsTable}
                WHERE ${AuthDBConstants.CreatedAtColumn} <= ?
                """.trimIndent()
            )
                .apply {
                    setLong(1, instant.let(DatabaseMappers.instant.reverse))
                }
                .use(PreparedStatement::executeUpdate)
        }
    }
}
