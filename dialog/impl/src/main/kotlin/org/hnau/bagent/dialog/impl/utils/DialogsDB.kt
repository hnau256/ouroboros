package org.hnau.bagent.dialog.impl.utils

import org.hnau.bagent.db.utils.buildList
import org.hnau.bagent.dialog.api.DialogId
import java.sql.Connection
import java.sql.PreparedStatement

private object DialogsDBConstants {

    const val DialogsTable = "dialogs"
    const val IdColumn = "id"
    const val DescriptionColumn = "description"

    const val MessagesTable = "dialog_messages"
    const val DialogIdColumn = "dialog_id"
    const val IndexColumn = "message_index"
    const val MessageColumn = "message"
}

internal fun Connection.insertDialog(
    id: DialogId,
    description: String,
) {
    prepareStatement(
        """
        INSERT INTO ${DialogsDBConstants.DialogsTable} (
            ${DialogsDBConstants.IdColumn},
            ${DialogsDBConstants.DescriptionColumn}
        )
        VALUES (?, ?)
        """.trimIndent()
    )
        .apply {
            setString(1, id.let(DialogId.stringMapper.reverse))
            setString(2, description)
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

internal data class DBDialogRow(
    val id: DialogId,
    val description: String,
    val lastMessage: IndexedValue<DBMessage>,
)

internal fun Connection.readAllDialogs(): List<DBDialogRow> = prepareStatement(
    """
    SELECT d.${DialogsDBConstants.IdColumn},
           d.${DialogsDBConstants.DescriptionColumn},
           m.${DialogsDBConstants.IndexColumn},
           m.${DialogsDBConstants.MessageColumn}
    FROM ${DialogsDBConstants.DialogsTable} d
    JOIN ${DialogsDBConstants.MessagesTable} m
        ON m.${DialogsDBConstants.DialogIdColumn} = d.${DialogsDBConstants.IdColumn}
    WHERE m.${DialogsDBConstants.IndexColumn} = (
        SELECT MAX(${DialogsDBConstants.IndexColumn})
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
                        id = getString(DialogsDBConstants.IdColumn).let(DialogId.stringMapper.direct),
                        description = getString(DialogsDBConstants.DescriptionColumn),
                        lastMessage = IndexedValue(
                            index = getInt(DialogsDBConstants.IndexColumn),
                            value = DialogJson.decodeFromString(
                                DBMessage.serializer(),
                                getString(DialogsDBConstants.MessageColumn),
                            ),
                        ),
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
