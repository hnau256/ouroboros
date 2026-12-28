package org.hnau.ouroboros.db

import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.db.utils.buildList
import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.processor.api.async.AsyncLaunchInfo
import org.hnau.ouroboros.processor.api.storage.AsyncsStorage

class AsyncsStorageImpl(
    private val dependencies: Dependencies,
) {

    private companion object {

        const val AsyncsTable = "asyncs"
        const val AsyncsUserIdColumn = "user_id"
        const val AsyncsLaunchInfoColumn = "launch_info"
    }

    @Pipe(fromArguments = true)
    interface Dependencies {

        val dbAccessor: DBAccessor

        companion object
    }

    val api: AsyncsStorage = AsyncsStorage(
        read = { userId ->
            dependencies.dbAccessor.withConnection { connection ->
                connection
                    .prepareStatement(
                        """
                        SELECT $AsyncsLaunchInfoColumn
                        FROM $AsyncsTable
                        WHERE $AsyncsUserIdColumn = ?
                        """.trimIndent()
                    )
                    .apply {
                        setString(1, userId.let(UserId.stringMapper.reverse))
                    }
                    .use { statement ->
                        statement
                            .executeQuery()
                            .use { resultSet ->
                                buildList(resultSet = resultSet) {
                                    getString(AsyncsLaunchInfoColumn)
                                        .let(AsyncLaunchInfo.jsonMapper.direct)
                                }
                            }
                    }
            }
        },
        addToDB = { userId, asyncLaunchInfos ->
            dependencies.dbAccessor.withConnection { connection ->
                val encodedUserId = userId.let(UserId.stringMapper.reverse)
                connection
                    .prepareStatement(
                        """
                        INSERT OR IGNORE INTO $AsyncsTable (
                            $AsyncsUserIdColumn,
                            $AsyncsLaunchInfoColumn
                        )
                        VALUES (?, ?)
                        """.trimIndent()
                    )
                    .use { statement ->
                        asyncLaunchInfos.forEach { asyncLaunchInfo ->
                            statement.setString(1, encodedUserId)
                            statement.setString(2, asyncLaunchInfo.let(AsyncLaunchInfo.jsonMapper.reverse))
                            statement.addBatch()
                        }
                        statement.executeBatch()
                    }
            }
        },
        removeFromDB = { userId, asyncLaunchInfo ->
            dependencies.dbAccessor.withConnection { connection ->
                connection
                    .prepareStatement(
                        """
                        DELETE FROM $AsyncsTable
                        WHERE $AsyncsUserIdColumn = ?
                          AND $AsyncsLaunchInfoColumn = ?
                        """.trimIndent()
                    )
                    .apply {
                        setString(1, userId.let(UserId.stringMapper.reverse))
                        setString(2, asyncLaunchInfo.let(AsyncLaunchInfo.jsonMapper.reverse))
                    }
                    .use { statement -> statement.executeUpdate() }
            }
        },
    )
}
