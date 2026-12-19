package org.hnau.ouroboros.db.async

import arrow.core.NonEmptyList
import org.hnau.ouroboros.db.utils.buildList
import org.hnau.ouroboros.dto.user.UserId
import java.sql.Connection
import java.sql.PreparedStatement

internal object AsyncsDBConstants {

    const val AsyncsTable = "asyncs"
    const val UserIdColumn = "user_id"
    const val LaunchInfoColumn = "launch_info"
}

fun Connection.readAsyncLaunchInfos(
    userId: UserId,
): List<AsyncLaunchInfo> = prepareStatement(
    """
    SELECT ${AsyncsDBConstants.LaunchInfoColumn}
    FROM ${AsyncsDBConstants.AsyncsTable}
    WHERE ${AsyncsDBConstants.UserIdColumn} = ?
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
                    getString(AsyncsDBConstants.LaunchInfoColumn)
                        .let(AsyncLaunchInfo.jsonMapper.direct)
                }
            }
    }

fun Connection.insertAsyncLaunchInfos(
    userId: UserId,
    asyncLaunchInfos: NonEmptyList<AsyncLaunchInfo>,
) {

    val encodedUserId = userId.let(UserId.stringMapper.reverse)

    prepareStatement(
        """
        INSERT OR IGNORE INTO ${AsyncsDBConstants.AsyncsTable} (
            ${AsyncsDBConstants.UserIdColumn},
            ${AsyncsDBConstants.LaunchInfoColumn}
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

fun Connection.deleteAsync(
    userId: UserId,
    asyncLaunchInfo: AsyncLaunchInfo,
) {
    prepareStatement(
        """
        DELETE FROM ${AsyncsDBConstants.AsyncsTable}
        WHERE ${AsyncsDBConstants.UserIdColumn} = ?
          AND ${AsyncsDBConstants.LaunchInfoColumn} = ?
        """.trimIndent()
    )
        .apply {
            setString(1, userId.let(UserId.stringMapper.reverse))
            setString(2, asyncLaunchInfo.let(AsyncLaunchInfo.jsonMapper.reverse))
        }
        .use(PreparedStatement::executeUpdate)
}
