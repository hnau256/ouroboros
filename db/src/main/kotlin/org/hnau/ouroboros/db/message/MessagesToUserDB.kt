package org.hnau.ouroboros.db.message

import kotlinx.serialization.json.Json
import org.hnau.commons.kotlin.Timestamped
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.toMapper
import org.hnau.ouroboros.db.DatabaseMappers
import org.hnau.ouroboros.db.utils.buildList
import org.hnau.ouroboros.processor.api.message.MessageToUser
import org.hnau.ouroboros.dto.user.UserId
import java.sql.Connection
import java.sql.PreparedStatement

internal object MessagesToUserDBConstants {

    const val MessagesTable = "messages_to_user"
    const val UserIdColumn = "user_id"
    const val TimestampColumn = "timestamp"
    const val MessageColumn = "message"
    const val IsReadColumn = "is_read"
}

internal val messageToUserJsonMapper: Mapper<String, MessageToUser> =
    Json.toMapper(MessageToUser.serializer())

fun Connection.readUnreadMessagesToUser(
    userId: UserId,
): List<Timestamped<MessageToUser>> = prepareStatement(
    """
    SELECT ${MessagesToUserDBConstants.TimestampColumn},
           ${MessagesToUserDBConstants.MessageColumn}
    FROM ${MessagesToUserDBConstants.MessagesTable}
    WHERE ${MessagesToUserDBConstants.UserIdColumn} = ?
      AND ${MessagesToUserDBConstants.IsReadColumn} = 0
    ORDER BY ${MessagesToUserDBConstants.TimestampColumn}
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
                    Timestamped(
                        timestamp = getLong(MessagesToUserDBConstants.TimestampColumn)
                            .let(DatabaseMappers.instant.direct),
                        value = getString(MessagesToUserDBConstants.MessageColumn)
                            .let(messageToUserJsonMapper.direct),
                    )
                }
            }
    }

fun Connection.insertMessageToUser(
    userId: UserId,
    message: Timestamped<MessageToUser>,
) {
    prepareStatement(
        """
        INSERT INTO ${MessagesToUserDBConstants.MessagesTable} (
            ${MessagesToUserDBConstants.UserIdColumn},
            ${MessagesToUserDBConstants.TimestampColumn},
            ${MessagesToUserDBConstants.MessageColumn}
        )
        VALUES (?, ?, ?)
        """.trimIndent()
    )
        .apply {
            setString(1, userId.let(UserId.stringMapper.reverse))
            setLong(2, message.timestamp.let(DatabaseMappers.instant.reverse))
            setString(3, message.value.let(messageToUserJsonMapper.reverse))
        }
        .use(PreparedStatement::executeUpdate)
}

fun Connection.markAllMessagesToUserAsRead(
    userId: UserId,
) {
    prepareStatement(
        """
        UPDATE ${MessagesToUserDBConstants.MessagesTable}
        SET ${MessagesToUserDBConstants.IsReadColumn} = 1
        WHERE ${MessagesToUserDBConstants.UserIdColumn} = ?
          AND ${MessagesToUserDBConstants.IsReadColumn} = 0
        """.trimIndent()
    )
        .apply {
            setString(1, userId.let(UserId.stringMapper.reverse))
        }
        .use(PreparedStatement::executeUpdate)
}
