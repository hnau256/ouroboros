package org.hnau.bagent.processor.db

import kotlinx.serialization.encodeToString
import org.hnau.bagent.processor.task.TaskStorage
import org.hnau.bagent.processor.task.TaskId
import org.hnau.bagent.processor.message.TaskMessage
import org.hnau.bagent.processor.db.utils.DBAccessor
import org.hnau.commons.kotlin.foldBoolean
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
                    setString(1, message.content())
                    setString(2, TaskId.stringMapper.reverse(taskId))
                    setLong(3, message.timestamp.toEpochMilliseconds())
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
                    setInt(
                        1,
                        isArchived.foldBoolean(
                            ifTrue = { 1 },
                            ifFalse = { 0 },
                        ),
                    )
                    setString(2, TaskId.stringMapper.reverse(taskId))
                }
                .use(PreparedStatement::executeUpdate)
        }
    }
}

private fun Connection.insertMessage(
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
            setString(1, TaskId.stringMapper.reverse(taskId))
            setLong(2, message.timestamp.toEpochMilliseconds())
            setString(3, message.content())
        }
        .use(PreparedStatement::executeUpdate)
}

private fun TaskMessage.content(): String = JsonDB.encodeToString(kind)
