package org.hnau.bagent.db

import org.hnau.bagent.db.utils.buildList
import org.hnau.bagent.dto.user.UserId
import java.sql.Connection
import java.sql.PreparedStatement

fun Connection.readUserIds(): List<UserId> = prepareStatement(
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

fun Connection.insertUser(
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
