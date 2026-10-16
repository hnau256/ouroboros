package org.hnau.bagent.processor.db

import org.hnau.bagent.processor.db.utils.DBAccessor
import org.hnau.bagent.processor.message.TaskMessage
import org.hnau.bagent.processor.task.TaskId
import org.hnau.bagent.processor.task.TaskStorage
import org.hnau.bagent.processor.task.Timestamp
import org.hnau.commons.kotlin.KeyValue
import java.sql.Connection
import java.sql.PreparedStatement

internal class DBTaskStorage(
    private val db: DBAccessor,
    private val taskId: TaskId,
) : TaskStorage {

    override suspend fun saveMessage(message: KeyValue<Timestamp, TaskMessage>) {
        db.withConnection { connection ->
            connection.saveMessage(
                taskId = taskId,
                message = message,
            )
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

internal fun Connection.saveMessage(
    taskId: TaskId,
    message: KeyValue<Timestamp, TaskMessage>,
) {
    prepareStatement(
        """
        INSERT INTO ${MessagesDBConstants.MessagesTable} (
            ${MessagesDBConstants.TaskIdColumn},
            ${MessagesDBConstants.TimestampColumn},
            ${MessagesDBConstants.MessageColumn}
        )
        VALUES (?, ?, ?)
        ON CONFLICT (${MessagesDBConstants.TaskIdColumn}, ${MessagesDBConstants.TimestampColumn})
            DO UPDATE SET ${MessagesDBConstants.MessageColumn} = excluded.${MessagesDBConstants.MessageColumn}
        """.trimIndent()
    )
        .apply {
            setString(1, taskId.let(TaskId.stringMapper.reverse))
            setLong(2, message.key.let(Timestamp.longMapper.reverse))
            setString(3, message.value.let(DatabaseMappers.message.reverse))
        }
        .use(PreparedStatement::executeUpdate)
}
