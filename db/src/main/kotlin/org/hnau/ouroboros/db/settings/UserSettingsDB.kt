package org.hnau.ouroboros.db.settings

import org.hnau.ouroboros.db.UsersDBConstants
import org.hnau.ouroboros.dto.user.UserId
import org.hnau.commons.kotlin.ifFalse
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.Types

internal fun Connection.readUserSettingsRow(
    userId: UserId,
): UserSettingsColumnValues<String?> {
    return prepareStatement(
        """
        SELECT ${UserSettingsColumn.LLMConnectionConfig.columnName},
               ${UserSettingsColumn.Memory.columnName},
               ${UserSettingsColumn.LastReadMessageTimestamp.columnName}
        FROM ${UsersDBConstants.UsersTable}
        WHERE ${UsersDBConstants.UserIdColumn} = ?
        """.trimIndent()
    )
        .apply {
            setString(1, userId.let(UserId.stringMapper.reverse))
        }
        .use { statement ->
            statement
                .executeQuery()
                .use { resultSet ->
                    resultSet.next().ifFalse { error("User $userId not found") }
                    UserSettingsColumnValues.create { column ->
                        resultSet.getString(column.columnName)
                    }
                }
        }
}

internal fun Connection.updateUserSetting(
    userId: UserId,
    column: UserSettingsColumn,
    value: String?,
) {
    prepareStatement(
        """
        UPDATE ${UsersDBConstants.UsersTable}
        SET ${column.columnName} = ?
        WHERE ${UsersDBConstants.UserIdColumn} = ?
        """.trimIndent()
    )
        .apply {
            if (value == null) {
                setNull(1, Types.VARCHAR)
            } else {
                setString(1, value)
            }
            setString(2, userId.let(UserId.stringMapper.reverse))
        }
        .use(PreparedStatement::executeUpdate)
}
