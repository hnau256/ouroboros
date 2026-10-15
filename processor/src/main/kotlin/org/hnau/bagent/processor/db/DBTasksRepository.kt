package org.hnau.bagent.processor.db

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.decodeFromString
import org.hnau.bagent.processor.task.TaskInfo
import org.hnau.bagent.processor.task.TaskRecord
import org.hnau.bagent.processor.task.TaskRepositoryImpl
import org.hnau.bagent.processor.task.TaskId
import org.hnau.bagent.processor.message.TaskMessage
import org.hnau.bagent.processor.db.utils.DBAccessor
import org.hnau.bagent.processor.db.utils.buildList
import org.hnau.commons.kotlin.KeyValue
import java.sql.Connection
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
            val repository = TaskRepositoryImpl(
                storage = DBTaskStorage(
                    db = accessor,
                    taskId = record.id,
                ),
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
           m.${MessagesDBConstants.TimestampColumn}, m.${MessagesDBConstants.MessageColumn}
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
    val timestamp = getLong(MessagesDBConstants.TimestampColumn)
    if (wasNull()) {
        return null
    }
    return TaskMessage(
        timestamp = Instant.fromEpochMilliseconds(timestamp),
        kind = JsonDB.decodeFromString(
            checkNotNull(getString(MessagesDBConstants.MessageColumn)),
        ),
    )
}
