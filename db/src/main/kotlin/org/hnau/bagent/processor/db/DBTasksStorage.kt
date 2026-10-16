package org.hnau.bagent.processor.db

import arrow.core.NonEmptyList
import org.hnau.bagent.processor.db.utils.DBAccessor
import org.hnau.bagent.processor.db.utils.buildList
import org.hnau.bagent.processor.db.utils.inTransaction
import org.hnau.bagent.processor.message.TaskMessage
import org.hnau.bagent.processor.task.TaskId
import org.hnau.bagent.processor.task.TaskRecord
import org.hnau.bagent.processor.task.TaskStorage
import org.hnau.bagent.processor.task.TasksStorage
import org.hnau.bagent.processor.task.Timestamp
import org.hnau.bagent.processor.task.UserId
import org.hnau.commons.kotlin.KeyValue
import java.sql.Connection
import java.sql.PreparedStatement

class DBTasksStorage(
    private val dbAccessor: DBAccessor,
    private val userId: UserId,
) : TasksStorage {

    override suspend fun getTaskRecords(): List<KeyValue<TaskId, TaskRecord>> =
        dbAccessor.withConnection { connection -> connection.readTaskRecords(userId) }

    override suspend fun createTask(
        taskId: TaskId,
        messages: NonEmptyList<KeyValue<Timestamp, TaskMessage>>,
    ) {
        dbAccessor.withConnection { connection ->
            connection.inTransaction {
                insertTask(userId = userId, taskId = taskId)
                messages.forEach { message ->
                    saveMessage(
                        taskId = taskId,
                        message = message,
                    )
                }
            }
        }
    }

    override fun getTaskStorage(taskId: TaskId): TaskStorage = DBTaskStorage(
        db = dbAccessor,
        taskId = taskId,
    )
}

private fun Connection.readTaskRecords(userId: UserId): List<KeyValue<TaskId, TaskRecord>> = prepareStatement(
    """
    SELECT t.${TasksDBConstants.TaskIdColumn}, t.${TasksDBConstants.IsArchivedColumn},
           m.${MessagesDBConstants.TimestampColumn}, m.${MessagesDBConstants.MessageColumn}
    FROM ${TasksDBConstants.TasksTable} t
    LEFT JOIN ${MessagesDBConstants.MessagesTable} m
      ON m.${MessagesDBConstants.TaskIdColumn} = t.${TasksDBConstants.TaskIdColumn}
     AND m.${MessagesDBConstants.TimestampColumn} = (
         SELECT MAX(m2.${MessagesDBConstants.TimestampColumn})
         FROM ${MessagesDBConstants.MessagesTable} m2
         WHERE m2.${MessagesDBConstants.TaskIdColumn} = t.${TasksDBConstants.TaskIdColumn}
     )
    WHERE t.${TasksDBConstants.UserIdColumn} = ?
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
                    KeyValue(
                        key = getString(TasksDBConstants.TaskIdColumn).let(TaskId.stringMapper.direct),
                        value = TaskRecord(
                            isArchived = getInt(TasksDBConstants.IsArchivedColumn).let(DatabaseMappers.isArchived.direct),
                            lastMessage = KeyValue(
                                key = getLong(MessagesDBConstants.TimestampColumn)
                                    .let(Timestamp.longMapper.direct),
                                value = getString(MessagesDBConstants.MessageColumn)
                                    .let(::checkNotNull)
                                    .let(DatabaseMappers.message.direct),
                            ),
                        ),
                    )
                }
            }
    }

private fun Connection.insertTask(
    userId: UserId,
    taskId: TaskId,
) {
    prepareStatement(
        """
        INSERT INTO ${TasksDBConstants.TasksTable} (
            ${TasksDBConstants.TaskIdColumn},
            ${TasksDBConstants.UserIdColumn},
            ${TasksDBConstants.IsArchivedColumn}
        )
        VALUES (?, ?, ?)
        """.trimIndent()
    )
        .apply {
            setString(1, taskId.let(TaskId.stringMapper.reverse))
            setString(2, userId.let(UserId.stringMapper.reverse))
            setInt(3, DatabaseMappers.isArchived.reverse(false))
        }
        .use(PreparedStatement::executeUpdate)
}
