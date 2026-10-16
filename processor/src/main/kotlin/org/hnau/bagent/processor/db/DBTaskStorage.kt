package org.hnau.bagent.processor.db

import org.hnau.bagent.processor.db.utils.DBAccessor
import org.hnau.bagent.processor.message.TaskMessage
import org.hnau.bagent.processor.task.TaskId
import org.hnau.bagent.processor.task.TaskStorage
import org.hnau.bagent.processor.task.Timestamp
import java.sql.Connection
import java.sql.PreparedStatement

internal class DBTaskStorage(
    private val db: DBAccessor,
    private val taskId: TaskId,
) : TaskStorage {

    override suspend fun appendMessage(message: TaskMessage) {
        db.withConnection { connection ->
            connection.insertMessage(
                taskId = taskId,
                message = message,
            )
        }
    }

    override suspend fun updateMessage(message: TaskMessage) {
        db.withConnection { connection ->
            connection
                .prepareStatement(
                    """
                    UPDATE ${MessagesDBConstants.MessagesTable}
                        SET ${MessagesDBConstants.MessageColumn} = ?
                    WHERE ${MessagesDBConstants.TaskIdColumn} = ? AND ${MessagesDBConstants.TimestampColumn} = ?
                    """.trimIndent()
                )
                .apply {
                    setString(1, message.kind.let(DatabaseMappers.messageKind.reverse))
                    setString(2, taskId.let(TaskId.stringMapper.reverse))
                    setLong(3, message.timestamp.let(Timestamp.longMapper.reverse))
                }
                .use(PreparedStatement::executeUpdate)
        }
    }

    override suspend fun setArchived(isArchived: Boolean) {
        db.withConnection { connection ->
            connection
                .prepareStatement(
                    """
                    UPDATE ${TasksDBConstants.TasksTable}
                        SET ${TasksDBConstants.IsArchivedColumn} = ?
                    WHERE ${TasksDBConstants.TaskIdColumn} = ?
                    """.trimIndent()
                )
                .apply {
                    setInt(1, isArchived.let(DatabaseMappers.isArchived.reverse))
                    setString(2, taskId.let(TaskId.stringMapper.reverse))
                }
                .use(PreparedStatement::executeUpdate)
        }
    }
}

internal fun Connection.insertMessage(
    taskId: TaskId,
    message: TaskMessage,
) {
    prepareStatement(
        """
        INSERT INTO ${MessagesDBConstants.MessagesTable} (
            ${MessagesDBConstants.TaskIdColumn},
            ${MessagesDBConstants.TimestampColumn},
            ${MessagesDBConstants.MessageColumn}
        )
        VALUES (?, ?, ?)
        """.trimIndent()
    )
        .apply {
            setString(1, taskId.let(TaskId.stringMapper.reverse))
            setLong(2, message.timestamp.let(Timestamp.longMapper.reverse))
            setString(3, message.kind.let(DatabaseMappers.messageKind.reverse))
        }
        .use(PreparedStatement::executeUpdate)
}
