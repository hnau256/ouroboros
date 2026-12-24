package org.hnau.ouroboros.db.message

import kotlinx.serialization.json.Json
import org.hnau.commons.kotlin.Timestamped
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.toMapper
import org.hnau.ouroboros.db.DatabaseMappers
import org.hnau.ouroboros.db.utils.buildList
import org.hnau.ouroboros.dto.message.MessageToUser
import org.hnau.ouroboros.dto.message.MessageToUserRecord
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

fun Connection.readMessagesToUser(
    userId: UserId,
): List<Timestamped<MessageToUserRecord>> = prepareStatement(
    """
    SELECT ${MessagesToUserDBConstants.TimestampColumn},
           ${MessagesToUserDBConstants.MessageColumn},
           ${MessagesToUserDBConstants.IsReadColumn}
    FROM ${MessagesToUserDBConstants.MessagesTable}
    WHERE ${MessagesToUserDBConstants.UserIdColumn} = ?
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
                        value = MessageToUserRecord(
                            message = getString(MessagesToUserDBConstants.MessageColumn)
                                .let(messageToUserJsonMapper.direct),
                            isRead = getBoolean(MessagesToUserDBConstants.IsReadColumn),
                        ),
                    )
                }
            }
    }

fun Connection.insertMessageToUser(
    userId: UserId,
    message: Timestamped<MessageToUserRecord>,
) {
    prepareStatement(
        """
        INSERT INTO ${MessagesToUserDBConstants.MessagesTable} (
            ${MessagesToUserDBConstants.UserIdColumn},
            ${MessagesToUserDBConstants.TimestampColumn},
            ${MessagesToUserDBConstants.MessageColumn},
            ${MessagesToUserDBConstants.IsReadColumn}
        )
        VALUES (?, ?, ?, ?)
        """.trimIndent()
    )
        .apply {
            setString(1, userId.let(UserId.stringMapper.reverse))
            setLong(2, message.timestamp.let(DatabaseMappers.instant.reverse))
            setString(3, message.value.message.let(messageToUserJsonMapper.reverse))
            setBoolean(4, message.value.isRead)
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
