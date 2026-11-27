package org.hnau.bagent.db

import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.db.utils.buildList
import org.hnau.commons.gen.pipe.annotations.Pipe
import java.sql.Connection
import java.sql.PreparedStatement
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

class InstallationsStorage private constructor(
    private val dependencies: Dependencies,
    initialSkeletons: Map<InstallationIdHash, String>,
) {

    @Pipe
    interface Dependencies {

        val dbAccessor: DBAccessor

        val installationLifetime: Duration
    }

    private val skeletonsByIdHash: MutableMap<InstallationIdHash, String> =
        ConcurrentHashMap(initialSkeletons)

    fun find(
        idHash: InstallationIdHash,
    ): String? = skeletonsByIdHash[idHash]

    suspend fun save(
        idHash: InstallationIdHash,
        skeleton: String,
    ) {
        dependencies.dbAccessor.withConnection { connection ->
            connection.upsertInstallation(
                idHash = idHash,
                skeleton = skeleton,
                updatedAt = Clock.System.now(),
            )
        }
        skeletonsByIdHash[idHash] = skeleton
    }

    companion object {

        suspend fun create(
            dependencies: Dependencies,
        ): InstallationsStorage = InstallationsStorage(
            dependencies = dependencies,
            initialSkeletons = dependencies
                .dbAccessor
                .withConnection { connection ->
                    connection.deleteInstallationsUpdatedBefore(
                        instant = Clock.System.now() - dependencies.installationLifetime,
                    )
                    connection.readInstallations()
                },
        )

        private fun Connection.readInstallations(): Map<InstallationIdHash, String> = prepareStatement(
            """
            SELECT ${AuthDBConstants.IdHashColumn},
                   ${AuthDBConstants.SkeletonColumn}
            FROM ${AuthDBConstants.InstallationsTable}
            """.trimIndent()
        )
            .use { statement ->
                statement
                    .executeQuery()
                    .use { resultSet ->
                        buildList(resultSet = resultSet) {
                            getString(AuthDBConstants.IdHashColumn)
                                .let(InstallationIdHash.stringMapper.direct) to getString(AuthDBConstants.SkeletonColumn)
                        }
                    }
            }
            .toMap()

        private fun Connection.upsertInstallation(
            idHash: InstallationIdHash,
            skeleton: String,
            updatedAt: Instant,
        ) {
            prepareStatement(
                """
                INSERT OR REPLACE INTO ${AuthDBConstants.InstallationsTable} (
                    ${AuthDBConstants.IdHashColumn},
                    ${AuthDBConstants.SkeletonColumn},
                    ${AuthDBConstants.UpdatedAtColumn}
                )
                VALUES (?, ?, ?)
                """.trimIndent()
            )
                .apply {
                    setString(1, idHash.let(InstallationIdHash.stringMapper.reverse))
                    setString(2, skeleton)
                    setLong(3, updatedAt.let(DatabaseMappers.instant.reverse))
                }
                .use(PreparedStatement::executeUpdate)
        }

        private fun Connection.deleteInstallationsUpdatedBefore(
            instant: Instant,
        ) {
            prepareStatement(
                """
                DELETE FROM ${AuthDBConstants.InstallationsTable}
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
