package org.hnau.bagent.processor.db

import kotlinx.serialization.encodeToString
import org.hnau.bagent.processor.task.TaskStorage
import org.hnau.bagent.processor.message.MessageRole
import org.hnau.bagent.processor.task.TaskId
import org.hnau.bagent.processor.message.TaskMessage
import org.hnau.bagent.processor.message.foldRaw
import org.hnau.bagent.processor.db.utils.DBAccessor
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
                        SET ${MessagesDBConstants.RoleColumn} = ?, ${MessagesDBConstants.MessageColumn} = ?
                    WHERE ${MessagesDBConstants.TaskIdColumn} = ? AND ${MessagesDBConstants.TimestampColumn} = ?
                    """.trimIndent()
                )
                .apply {
                    setString(1, MessageRole.stringMapper.reverse(message.role))
                    setString(2, message.content())
                    setString(3, TaskId.stringMapper.reverse(taskId))
                    setLong(4, message.timestamp.toEpochMilliseconds())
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
                    setInt(1, if (isArchived) 1 else 0)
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
            ${MessagesDBConstants.RoleColumn},
            ${MessagesDBConstants.MessageColumn}
        )
        VALUES (?, ?, ?, ?)
        """.trimIndent()
    )
        .apply {
            setString(1, TaskId.stringMapper.reverse(taskId))
            setLong(2, message.timestamp.toEpochMilliseconds())
            setString(3, MessageRole.stringMapper.reverse(message.role))
            setString(4, message.content())
        }
        .use(PreparedStatement::executeUpdate)
}

private fun TaskMessage.content(): String = kind.foldRaw(
    ifSystem = { messageJson.encodeToString(TaskMessage.Kind.System.serializer(), it) },
    ifUser = { messageJson.encodeToString(TaskMessage.Kind.User.serializer(), it) },
    ifAssistant = { messageJson.encodeToString(TaskMessage.Kind.Assistant.serializer(), it) },
)
