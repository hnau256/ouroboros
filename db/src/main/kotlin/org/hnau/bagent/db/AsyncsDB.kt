package org.hnau.bagent.db

import org.hnau.bagent.db.utils.buildList
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.user.UserId
import java.sql.Connection
import java.sql.PreparedStatement

internal object AsyncsDBConstants {

    const val AsyncsTable = "asyncs"
    const val UserIdColumn = "user_id"
    const val DescriptionColumn = "description"
    const val TypeColumn = "type"
}

data class AsyncRecord(
    val description: MarkDown,
    val type: String,
)

fun Connection.readAsyncs(
    userId: UserId,
): List<AsyncRecord> = prepareStatement(
    """
    SELECT ${AsyncsDBConstants.DescriptionColumn},
           ${AsyncsDBConstants.TypeColumn}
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
                    AsyncRecord(
                        description = getString(AsyncsDBConstants.DescriptionColumn)
                            .let(MarkDown.stringMapper.direct),
                        type = getString(AsyncsDBConstants.TypeColumn),
                    )
                }
            }
    }

fun Connection.insertAsync(
    userId: UserId,
    record: AsyncRecord,
): Boolean = prepareStatement(
    """
    INSERT OR IGNORE INTO ${AsyncsDBConstants.AsyncsTable} (
        ${AsyncsDBConstants.UserIdColumn},
        ${AsyncsDBConstants.DescriptionColumn},
        ${AsyncsDBConstants.TypeColumn}
    )
    VALUES (?, ?, ?)
    """.trimIndent()
)
    .apply {
        setString(1, userId.let(UserId.stringMapper.reverse))
        setString(2, record.description.let(MarkDown.stringMapper.reverse))
        setString(3, record.type)
    }
    .use { statement ->
        statement.executeUpdate() > 0
    }

fun Connection.deleteAsync(
    userId: UserId,
    description: MarkDown,
) {
    prepareStatement(
        """
        DELETE FROM ${AsyncsDBConstants.AsyncsTable}
        WHERE ${AsyncsDBConstants.UserIdColumn} = ?
          AND ${AsyncsDBConstants.DescriptionColumn} = ?
        """.trimIndent()
    )
        .apply {
            setString(1, userId.let(UserId.stringMapper.reverse))
            setString(2, description.let(MarkDown.stringMapper.reverse))
        }
        .use(PreparedStatement::executeUpdate)
}
