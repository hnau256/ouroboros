package org.hnau.bagent.dialog.impl.utils

import org.hnau.bagent.db.utils.buildList
import org.hnau.bagent.dialog.api.DialogId
import org.hnau.commons.kotlin.KeyValue
import java.sql.Connection
import java.sql.PreparedStatement

private object DialogsDBConstants {

    const val DialogsTable = "dialogs"
    const val IdColumn = "id"
    const val StateColumn = "state"
    const val IsTerminatedColumn = "is_terminated"

    const val MessagesTable = "dialog_messages"
    const val DialogIdColumn = "dialog_id"
    const val IndexColumn = "message_index"
    const val MessageColumn = "message"
}

internal fun Connection.insertDialog(
    id: DialogId,
    state: String,
) {
    prepareStatement(
        """
        INSERT INTO ${DialogsDBConstants.DialogsTable} (
            ${DialogsDBConstants.IdColumn},
            ${DialogsDBConstants.StateColumn},
            ${DialogsDBConstants.IsTerminatedColumn}
        )
        VALUES (?, ?, 0)
        """.trimIndent()
    )
        .apply {
            setString(1, id.let(DialogId.stringMapper.reverse))
            setString(2, state)
        }
        .use(PreparedStatement::executeUpdate)
}

internal fun Connection.updateDialogState(
    id: DialogId,
    state: String,
) {
    prepareStatement(
        """
        UPDATE ${DialogsDBConstants.DialogsTable}
            SET ${DialogsDBConstants.StateColumn} = ?
        WHERE ${DialogsDBConstants.IdColumn} = ?
        """.trimIndent()
    )
        .apply {
            setString(1, state)
            setString(2, id.let(DialogId.stringMapper.reverse))
        }
        .use(PreparedStatement::executeUpdate)
}

internal fun Connection.setDialogTerminated(
    id: DialogId,
) {
    prepareStatement(
        """
        UPDATE ${DialogsDBConstants.DialogsTable}
            SET ${DialogsDBConstants.IsTerminatedColumn} = 1
        WHERE ${DialogsDBConstants.IdColumn} = ?
        """.trimIndent()
    )
        .apply {
            setString(1, id.let(DialogId.stringMapper.reverse))
        }
        .use(PreparedStatement::executeUpdate)
}

internal fun Connection.saveDialogMessage(
    id: DialogId,
    index: Int,
    message: DBMessage,
) {
    prepareStatement(
        """
        INSERT INTO ${DialogsDBConstants.MessagesTable} (
            ${DialogsDBConstants.DialogIdColumn},
            ${DialogsDBConstants.IndexColumn},
            ${DialogsDBConstants.MessageColumn}
        )
        VALUES (?, ?, ?)
        ON CONFLICT (${DialogsDBConstants.DialogIdColumn}, ${DialogsDBConstants.IndexColumn})
            DO UPDATE SET ${DialogsDBConstants.MessageColumn} = excluded.${DialogsDBConstants.MessageColumn}
        """.trimIndent()
    )
        .apply {
            setString(1, id.let(DialogId.stringMapper.reverse))
            setInt(2, index)
            setString(3, DialogJson.encodeToString(DBMessage.serializer(), message))
        }
        .use(PreparedStatement::executeUpdate)
}

internal fun Connection.readActiveDialogs(): List<KeyValue<DialogId, String>> = prepareStatement(
    """
    SELECT ${DialogsDBConstants.IdColumn},
           ${DialogsDBConstants.StateColumn}
    FROM ${DialogsDBConstants.DialogsTable}
    WHERE ${DialogsDBConstants.IsTerminatedColumn} = 0
    """.trimIndent()
)
    .use { statement ->
        statement
            .executeQuery()
            .use { resultSet ->
                buildList(resultSet = resultSet) {
                    KeyValue(
                        key = getString(DialogsDBConstants.IdColumn).let(DialogId.stringMapper.direct),
                        value = getString(DialogsDBConstants.StateColumn),
                    )
                }
            }
    }

internal fun Connection.readDialogMessages(
    id: DialogId,
): List<DBMessage> = prepareStatement(
    """
    SELECT ${DialogsDBConstants.MessageColumn}
    FROM ${DialogsDBConstants.MessagesTable}
    WHERE ${DialogsDBConstants.DialogIdColumn} = ?
    ORDER BY ${DialogsDBConstants.IndexColumn}
    """.trimIndent()
)
    .apply {
        setString(1, id.let(DialogId.stringMapper.reverse))
    }
    .use { statement ->
        statement
            .executeQuery()
            .use { resultSet ->
                buildList(resultSet = resultSet) {
                    DialogJson.decodeFromString(
                        DBMessage.serializer(),
                        getString(DialogsDBConstants.MessageColumn),
                    )
                }
            }
    }

internal fun Connection.readLastDialogMessage(
    id: DialogId,
): IndexedValue<DBMessage>? = prepareStatement(
    """
    SELECT ${DialogsDBConstants.IndexColumn},
           ${DialogsDBConstants.MessageColumn}
    FROM ${DialogsDBConstants.MessagesTable}
    WHERE ${DialogsDBConstants.DialogIdColumn} = ?
    ORDER BY ${DialogsDBConstants.IndexColumn} DESC
    LIMIT 1
    """.trimIndent()
)
    .apply {
        setString(1, id.let(DialogId.stringMapper.reverse))
    }
    .use { statement ->
        statement
            .executeQuery()
            .use { resultSet ->
                buildList(resultSet = resultSet) {
                    IndexedValue(
                        index = getInt(DialogsDBConstants.IndexColumn),
                        value = DialogJson.decodeFromString(
                            DBMessage.serializer(),
                            getString(DialogsDBConstants.MessageColumn),
                        ),
                    )
                }
            }
    }
    .firstOrNull()
