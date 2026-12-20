package org.hnau.ouroboros.db

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.db.utils.buildList
import org.hnau.ouroboros.dto.user.UserId
import java.sql.Connection
import java.sql.PreparedStatement
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

class SessionsStorage private constructor(
    private val dependencies: Dependencies,
    initialSessions: Map<InstallationIdHash, UserId>,
) {

    @Pipe
    interface Dependencies {

        val dbAccessor: DBAccessor

        val sessionLifetime: Duration
    }

    val sessions: StateFlow<Map<InstallationIdHash, UserId>>
        field = initialSessions.toMutableStateFlowAsInitial()

    suspend fun save(
        idHash: InstallationIdHash,
        userId: UserId,
    ) {
        dependencies.dbAccessor.withConnection { connection ->
            connection.upsertSession(
                idHash = idHash,
                userId = userId,
                updatedAt = Clock.System.now(),
            )
        }
        sessions.update { sessions -> sessions + (idHash to userId) }
    }

    suspend fun touch(
        idHash: InstallationIdHash,
    ) {
        sessions.value[idHash]?.let { userId ->
            save(
                idHash = idHash,
                userId = userId,
            )
        }
    }

    suspend fun remove(
        idHash: InstallationIdHash,
    ) {
        dependencies.dbAccessor.withConnection { connection ->
            connection.deleteSession(
                idHash = idHash,
            )
        }
        sessions.update { sessions -> sessions - idHash }
    }

    companion object {

        suspend fun create(
            dependencies: Dependencies,
        ): SessionsStorage = SessionsStorage(
            dependencies = dependencies,
            initialSessions = dependencies
                .dbAccessor
                .withConnection { connection ->
                    connection.deleteSessionsUpdatedBefore(
                        instant = Clock.System.now() - dependencies.sessionLifetime,
                    )
                    connection.readSessions()
                },
        )

        private fun Connection.readSessions(): Map<InstallationIdHash, UserId> = prepareStatement(
            """
            SELECT ${AuthDBConstants.IdHashColumn},
                   ${AuthDBConstants.UserIdColumn}
            FROM ${AuthDBConstants.SessionsTable}
            """.trimIndent()
        )
            .use { statement ->
                statement
                    .executeQuery()
                    .use { resultSet ->
                        buildList(resultSet = resultSet) {
                            getString(AuthDBConstants.IdHashColumn)
                                .let(InstallationIdHash.stringMapper.direct) to getString(AuthDBConstants.UserIdColumn)
                                .let(UserId.stringMapper.direct)
                        }
                    }
            }
            .toMap()

        private fun Connection.upsertSession(
            idHash: InstallationIdHash,
            userId: UserId,
            updatedAt: Instant,
        ) {
            prepareStatement(
                """
                INSERT OR REPLACE INTO ${AuthDBConstants.SessionsTable} (
                    ${AuthDBConstants.IdHashColumn},
                    ${AuthDBConstants.UserIdColumn},
                    ${AuthDBConstants.UpdatedAtColumn}
                )
                VALUES (?, ?, ?)
                """.trimIndent()
            )
                .apply {
                    setString(1, idHash.let(InstallationIdHash.stringMapper.reverse))
                    setString(2, userId.let(UserId.stringMapper.reverse))
                    setLong(3, updatedAt.let(DatabaseMappers.instant.reverse))
                }
                .use(PreparedStatement::executeUpdate)
        }

        private fun Connection.deleteSession(
            idHash: InstallationIdHash,
        ) {
            prepareStatement(
                """
                DELETE FROM ${AuthDBConstants.SessionsTable}
                WHERE ${AuthDBConstants.IdHashColumn} = ?
                """.trimIndent()
            )
                .apply {
                    setString(1, idHash.let(InstallationIdHash.stringMapper.reverse))
                }
                .use(PreparedStatement::executeUpdate)
        }

        private fun Connection.deleteSessionsUpdatedBefore(
            instant: Instant,
        ) {
            prepareStatement(
                """
                DELETE FROM ${AuthDBConstants.SessionsTable}
                WHERE ${AuthDBConstants.UpdatedAtColumn} <= ?
                """.trimIndent()
            )
                .apply {
                    setLong(1, instant.let(DatabaseMappers.instant.reverse))
                }
                .use(PreparedStatement::executeUpdate)
        }
    }
}
