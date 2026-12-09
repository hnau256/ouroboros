package org.hnau.bagent.db.settings

import org.hnau.bagent.db.UsersDBConstants
import org.hnau.bagent.dto.user.UserId
import org.hnau.commons.kotlin.ifTrue
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.Types

internal data class UserSettingsRow(
    val llmConnectionConfig: String?,
    val memory: String?,
)

internal fun Connection.readUserSettingsRow(
    userId: UserId,
): UserSettingsRow? {
    return prepareStatement(
        """
        SELECT ${UserSettingsColumn.LLMConnectionConfig.columnName},
               ${UserSettingsColumn.Memory.columnName}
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
                    resultSet.next().ifTrue {
                        UserSettingsRow(
                            llmConnectionConfig = resultSet.getString(
                                UserSettingsColumn.LLMConnectionConfig.columnName,
                            ),
                            memory = resultSet.getString(
                                UserSettingsColumn.Memory.columnName,
                            ),
                        )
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
