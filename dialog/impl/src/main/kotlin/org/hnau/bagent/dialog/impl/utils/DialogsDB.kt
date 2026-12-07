package org.hnau.bagent.dialog.impl.utils

import arrow.core.NonEmptyList
import arrow.core.toNonEmptyListOrNull
import org.hnau.bagent.db.utils.buildList
import org.hnau.bagent.db.utils.epochMicroseconds
import org.hnau.bagent.db.utils.instantFromEpochMicroseconds
import org.hnau.bagent.dto.time.Timestamped
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet

private object DialogsDBConstants {

    const val DialogsTable = "dialogs"
    const val IdColumn = "id"
    const val DescriptionColumn = "description"
    const val IsTerminatedColumn = "is_terminated"

    const val MessagesTable = "messages"
    const val DialogIdColumn = "dialog_id"
    const val TimestampColumn = "timestamp"
    const val MessageColumn = "message"
}

@JvmInline
internal value class DBDialogKey(
    val id: Long,
)

internal fun Connection.insertDialog(
    description: String,
): DBDialogKey = prepareStatement(
    """
    INSERT INTO ${DialogsDBConstants.DialogsTable} (${DialogsDBConstants.DescriptionColumn})
    VALUES (?)
    RETURNING ${DialogsDBConstants.IdColumn}
    """.trimIndent()
)
    .apply {
        setString(1, description)
    }
    .use { statement ->
        statement
            .executeQuery()
            .use { resultSet ->
                buildList(resultSet = resultSet) {
                    DBDialogKey(getLong(DialogsDBConstants.IdColumn))
                }
            }
    }
    .first()

internal fun Connection.setDialogTerminated(
    key: DBDialogKey,
) {
    prepareStatement(
        """
        UPDATE ${DialogsDBConstants.DialogsTable}
            SET ${DialogsDBConstants.IsTerminatedColumn} = 1
        WHERE ${DialogsDBConstants.IdColumn} = ?
        """.trimIndent()
    )
        .apply {
            setLong(1, key.id)
        }
        .use(PreparedStatement::executeUpdate)
}

internal fun Connection.saveDialogMessage(
    key: DBDialogKey,
    message: Timestamped<DBMessage>,
) {
    prepareStatement(
        """
        INSERT INTO ${DialogsDBConstants.MessagesTable} (
            ${DialogsDBConstants.DialogIdColumn},
            ${DialogsDBConstants.TimestampColumn},
            ${DialogsDBConstants.MessageColumn}
        )
        VALUES (?, ?, ?)
        ON CONFLICT (${DialogsDBConstants.DialogIdColumn}, ${DialogsDBConstants.TimestampColumn})
            DO UPDATE SET ${DialogsDBConstants.MessageColumn} = excluded.${DialogsDBConstants.MessageColumn}
        """.trimIndent()
    )
        .apply {
            setLong(1, key.id)
            setLong(2, message.timestamp.epochMicroseconds)
            setString(3, DialogJson.encodeToString(DBMessage.serializer(), message.value))
        }
        .use(PreparedStatement::executeUpdate)
}

internal data class DBDialogRow(
    val key: DBDialogKey,
    val description: String,
    val lastMessage: Timestamped<DBMessage>,
)

internal fun Connection.readActiveDialogs(): List<DBDialogRow> = prepareStatement(
    """
    SELECT d.${DialogsDBConstants.IdColumn},
           d.${DialogsDBConstants.DescriptionColumn},
           m.${DialogsDBConstants.TimestampColumn},
           m.${DialogsDBConstants.MessageColumn}
    FROM ${DialogsDBConstants.DialogsTable} d
    JOIN ${DialogsDBConstants.MessagesTable} m
        ON m.${DialogsDBConstants.DialogIdColumn} = d.${DialogsDBConstants.IdColumn}
    WHERE d.${DialogsDBConstants.IsTerminatedColumn} = 0
      AND m.${DialogsDBConstants.TimestampColumn} = (
        SELECT MAX(${DialogsDBConstants.TimestampColumn})
        FROM ${DialogsDBConstants.MessagesTable}
        WHERE ${DialogsDBConstants.DialogIdColumn} = d.${DialogsDBConstants.IdColumn}
    )
    """.trimIndent()
)
    .use { statement ->
        statement
            .executeQuery()
            .use { resultSet ->
                buildList(resultSet = resultSet) {
                    DBDialogRow(
                        key = DBDialogKey(getLong(DialogsDBConstants.IdColumn)),
                        description = getString(DialogsDBConstants.DescriptionColumn),
                        lastMessage = readTimestampedMessage(),
                    )
                }
            }
    }

internal fun Connection.readDialogMessages(
    key: DBDialogKey,
): NonEmptyList<Timestamped<DBMessage>> = prepareStatement(
    """
    SELECT ${DialogsDBConstants.TimestampColumn},
           ${DialogsDBConstants.MessageColumn}
    FROM ${DialogsDBConstants.MessagesTable}
    WHERE ${DialogsDBConstants.DialogIdColumn} = ?
    ORDER BY ${DialogsDBConstants.TimestampColumn}
    """.trimIndent()
)
    .apply {
        setLong(1, key.id)
    }
    .use { statement ->
        statement
            .executeQuery()
            .use { resultSet ->
                buildList(resultSet = resultSet) {
                    readTimestampedMessage()
                }
            }
    }
    .toNonEmptyListOrNull()
    ?: error("Dialog ${key.id} has no messages")

private fun ResultSet.readTimestampedMessage(): Timestamped<DBMessage> = Timestamped(
    timestamp = instantFromEpochMicroseconds(getLong(DialogsDBConstants.TimestampColumn)),
    value = DialogJson.decodeFromString(
        DBMessage.serializer(),
        getString(DialogsDBConstants.MessageColumn),
    ),
)
