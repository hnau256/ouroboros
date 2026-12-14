package org.hnau.bagent.db.async

import org.hnau.bagent.db.utils.buildList
import org.hnau.bagent.dto.user.UserId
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
    SELECT ${AsyncsDBConstants.LaunchInfoColumn},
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

fun Connection.insertAsyncLaunchInfo(
    userId: UserId,
    asyncLaunchInfo: AsyncLaunchInfo,
): Boolean = prepareStatement(
    """
    INSERT OR IGNORE INTO ${AsyncsDBConstants.AsyncsTable} (
        ${AsyncsDBConstants.UserIdColumn},
        ${AsyncsDBConstants.LaunchInfoColumn},
    )
    VALUES (?, ?, ?)
    """.trimIndent()
)
    .apply {
        setString(1, userId.let(UserId.stringMapper.reverse))
        setString(2, asyncLaunchInfo.let(AsyncLaunchInfo.jsonMapper.reverse))
    }
    .use { statement ->
        statement.executeUpdate() > 0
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
