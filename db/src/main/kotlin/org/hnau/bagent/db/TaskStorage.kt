package org.hnau.bagent.db

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.db.utils.buildList
import org.hnau.bagent.dto.message.TaskMessage
import org.hnau.bagent.dto.task.TaskId
import org.hnau.bagent.dto.task.TaskRecord
import org.hnau.bagent.dto.task.Timestamp
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import java.sql.Connection
import java.sql.PreparedStatement

class TaskStorage(
    val dbAccessor: DBAccessor,
    val taskId: TaskId,
    initialRecord: TaskRecord,
) : TaskMediator {

    private val accessMutex = Mutex()

    val record: StateFlow<TaskRecord>
        field = initialRecord.toMutableStateFlowAsInitial()

    override suspend fun addNewMessage(
        message: TaskMessage,
    ) {
        writeLastMessage { lastMessage ->
            KeyValue(
                key = maxOf(
                    Timestamp.now(),
                    lastMessage.key.next,
                ),
                value = message,
            )
        }
    }

    override suspend fun updateLastMessage(
        update: TaskMessage.() -> TaskMessage,
    ) {
        writeLastMessage { lastMessage ->
            lastMessage.copy(
                value = lastMessage.value.run(update),
            )
        }
    }

    suspend fun readMessages(): List<KeyValue<Timestamp, TaskMessage>> =
        accessMutex.withLock {
            dbAccessor.withConnection { connection ->
                connection.readMessages(taskId = taskId)
            }
        }

    private suspend fun writeLastMessage(
        build: (KeyValue<Timestamp, TaskMessage>) -> KeyValue<Timestamp, TaskMessage>,
    ) {
        accessMutex.withLock {
            val newLastMessage = build(record.value.lastMessage)
            dbAccessor.withConnection { connection ->
                connection.saveMessage(
                    taskId = taskId,
                    timestamp = newLastMessage.key,
                    message = newLastMessage.value,
                )
            }
            record.update { record ->
                record.copy(
                    lastMessage = newLastMessage,
                )
            }
        }
    }

    override suspend fun setArchived(
        isArchived: Boolean,
    ) {
        accessMutex.withLock {
            dbAccessor.withConnection { connection ->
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
            record.update { record ->
                record.copy(
                    isArchived = isArchived,
                )
            }
        }
    }
}

internal fun Connection.readMessages(
    taskId: TaskId,
): List<KeyValue<Timestamp, TaskMessage>> = prepareStatement(
    """
    SELECT ${MessagesDBConstants.TimestampColumn},
           ${MessagesDBConstants.MessageColumn}
    FROM ${MessagesDBConstants.MessagesTable}
    WHERE ${MessagesDBConstants.TaskIdColumn} = ?
    ORDER BY ${MessagesDBConstants.TimestampColumn}
    """.trimIndent()
)
    .apply {
        setString(1, taskId.let(TaskId.stringMapper.reverse))
    }
    .use { statement ->
        statement
            .executeQuery()
            .use { resultSet ->
                buildList(resultSet = resultSet) {
                    KeyValue(
                        key = getLong(MessagesDBConstants.TimestampColumn)
                            .let(Timestamp.longMapper.direct),
                        value = getString(MessagesDBConstants.MessageColumn)
                            .let(DatabaseMappers.message.direct),
                    )
                }
            }
    }

internal fun Connection.saveMessage(
    taskId: TaskId,
    timestamp: Timestamp,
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
            ON CONFLICT (${MessagesDBConstants.TaskIdColumn}, ${MessagesDBConstants.TimestampColumn})
                DO UPDATE SET ${MessagesDBConstants.MessageColumn} = excluded.${MessagesDBConstants.MessageColumn}
        """.trimIndent()
    )
        .apply {
            setString(1, taskId.let(TaskId.stringMapper.reverse))
            setLong(2, timestamp.let(Timestamp.longMapper.reverse))
            setString(3, message.let(DatabaseMappers.message.reverse))
        }
        .use(PreparedStatement::executeUpdate)
}
