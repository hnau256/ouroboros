package org.hnau.bagent.processor.db

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.hnau.bagent.processor.TaskInfo
import org.hnau.bagent.processor.dto.MessageRole
import org.hnau.bagent.processor.dto.TaskId
import org.hnau.bagent.processor.dto.TaskMessage
import org.hnau.bagent.processor.dto.fold
import org.hnau.bagent.processor.dto.foldRaw
import org.hnau.bagent.processor.db.utils.DBAccessor
import org.hnau.bagent.processor.db.utils.buildList
import org.hnau.commons.kotlin.KeyValue
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import kotlin.time.Instant

suspend fun DBAccessor.getTasks(
    scope: CoroutineScope,
): StateFlow<List<KeyValue<TaskId, TaskInfo>>> {
    val accessor = this
    val records = withConnection { connection ->
        connection.readTaskRecords()
    }
    return MutableStateFlow(
        records.map { record ->
            val repository = DBTaskRepository(
                id = record.id,
                db = accessor,
                scope = scope,
                initial = record,
            )
            KeyValue(
                key = record.id,
                value = TaskInfo(
                    state = repository.state,
                    repository = repository,
                ),
            )
        }
    )
}

private fun Connection.readTaskRecords(): List<TaskRecord> = prepareStatement(
    """
    SELECT t.${TasksDBConstants.TaskIdColumn}, t.${TasksDBConstants.IsArchivedColumn},
           m.${MessagesDBConstants.TimestampColumn}, m.${MessagesDBConstants.RoleColumn}, m.${MessagesDBConstants.MessageColumn}
    FROM ${TasksDBConstants.TasksTable} t
    LEFT JOIN ${MessagesDBConstants.MessagesTable} m
      ON m.${MessagesDBConstants.TaskIdColumn} = t.${TasksDBConstants.TaskIdColumn}
     AND m.${MessagesDBConstants.TimestampColumn} = (
         SELECT MAX(m2.${MessagesDBConstants.TimestampColumn})
         FROM ${MessagesDBConstants.MessagesTable} m2
         WHERE m2.${MessagesDBConstants.TaskIdColumn} = t.${TasksDBConstants.TaskIdColumn}
     )
    """.trimIndent()
)
    .use { statement ->
        statement
            .executeQuery()
            .use { resultSet ->
                buildList(resultSet = resultSet) {
                    TaskRecord(
                        id = TaskId.stringMapper.direct(getString(TasksDBConstants.TaskIdColumn)),
                        isArchived = getInt(TasksDBConstants.IsArchivedColumn) != 0,
                        lastMessage = readLastMessage(),
                    )
                }
            }
    }

private fun ResultSet.readLastMessage(): TaskMessage? {
    val role = getString(MessagesDBConstants.RoleColumn)
        ?: return null
    val timestamp = Instant.fromEpochMilliseconds(getLong(MessagesDBConstants.TimestampColumn))
    val message = getString(MessagesDBConstants.MessageColumn)
    return TaskMessage(
        timestamp = timestamp,
        kind = MessageRole
            .stringMapper
            .direct(role)
            .fold(
                ifSystem = {
                    messageJson.decodeFromString(TaskMessage.Kind.System.serializer(), message)
                },
                ifUser = {
                    messageJson.decodeFromString(TaskMessage.Kind.User.serializer(), message)
                },
                ifAssistant = {
                    messageJson.decodeFromString(TaskMessage.Kind.Assistant.serializer(), message)
                },
            ),
    )
}

internal suspend fun DBAccessor.appendMessage(
    taskId: TaskId,
    message: TaskMessage,
) {
    withConnection { connection ->
        connection.insertMessage(
            taskId = taskId,
            message = message,
        )
    }
}

internal suspend fun DBAccessor.updateMessage(
    taskId: TaskId,
    message: TaskMessage,
) {
    withConnection { connection ->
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

internal suspend fun DBAccessor.setTaskArchived(
    taskId: TaskId,
    isArchived: Boolean,
) {
    withConnection { connection ->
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
