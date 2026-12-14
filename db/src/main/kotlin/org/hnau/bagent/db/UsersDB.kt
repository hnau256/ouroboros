package org.hnau.bagent.db

import org.hnau.bagent.db.settings.UserSettingsColumn
import org.hnau.bagent.db.settings.UserSettingsColumnValues
import org.hnau.bagent.db.utils.buildList
import org.hnau.bagent.dto.user.UserId
import java.sql.Connection
import java.sql.PreparedStatement

internal data class UserWithSettings(
    val userId: UserId,
    val settingsValues: UserSettingsColumnValues<String?>,
)

internal fun Connection.readUsersWithSettings(): List<UserWithSettings> = prepareStatement(
    """
    SELECT ${UsersDBConstants.UserIdColumn},
           ${UserSettingsColumn.LLMConnectionConfig.columnName},
           ${UserSettingsColumn.Memory.columnName},
           ${UserSettingsColumn.LastReadMessageTimestamp.columnName}
    FROM ${UsersDBConstants.UsersTable}
    """.trimIndent()
)
    .use { statement ->
        statement
            .executeQuery()
            .use { resultSet ->
                buildList(resultSet = resultSet) {
                    UserWithSettings(
                        userId = getString(UsersDBConstants.UserIdColumn)
                            .let(UserId.stringMapper.direct),
                        settingsValues = UserSettingsColumnValues.create { column ->
                            getString(column.columnName)
                        },
                    )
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
