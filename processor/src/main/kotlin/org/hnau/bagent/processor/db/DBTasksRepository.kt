package org.hnau.bagent.processor.db

import arrow.core.NonEmptyList
import arrow.core.nonEmptyListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.hnau.bagent.processor.db.utils.DBAccessor
import org.hnau.bagent.processor.db.utils.buildList
import org.hnau.bagent.processor.db.utils.inTransaction
import org.hnau.bagent.processor.message.TaskMessage
import org.hnau.bagent.processor.task.TaskId
import org.hnau.bagent.processor.task.TaskInfo
import org.hnau.bagent.processor.task.TaskRecord
import org.hnau.bagent.processor.task.TaskRepositoryImpl
import org.hnau.bagent.processor.task.TasksRepository
import org.hnau.bagent.processor.task.Timestamp
import org.hnau.commons.kotlin.KeyValue
import java.sql.Connection
import java.sql.PreparedStatement

class DBTasksRepository private constructor(
    private val dbAccessor: DBAccessor,
    private val scope: CoroutineScope,
    initialTasks: List<KeyValue<TaskId, TaskInfo>>,
) : TasksRepository {

    override val tasks: StateFlow<List<KeyValue<TaskId, TaskInfo>>>
        field = MutableStateFlow(initialTasks)

    override suspend fun createNewTask(
        initialMessages: NonEmptyList<TaskMessage.Kind.Request>,
    ) {
        val taskId = TaskId.new()
        val messages = initialMessages.tail.fold(
            initial = nonEmptyListOf(
                TaskMessage(
                    timestamp = Timestamp.now(),
                    kind = initialMessages.head,
                ),
            ),
        ) { messages, kind ->
            messages + TaskMessage(
                timestamp = messages.last().timestamp.next,
                kind = kind,
            )
        }
        dbAccessor.createTask(
            taskId = taskId,
            messages = messages,
        )
        tasks.update { tasks ->
            tasks + KeyValue(
                key = taskId,
                value = createTaskInfo(
                    dbAccessor = dbAccessor,
                    scope = scope,
                    taskId = taskId,
                    record = TaskRecord(
                        isArchived = false,
                        lastMessage = messages.last(),
                    ),
                ),
            )
        }
    }

    companion object {

        suspend fun create(
            dbAccessor: DBAccessor,
            scope: CoroutineScope,
        ): DBTasksRepository = DBTasksRepository(
            dbAccessor = dbAccessor,
            scope = scope,
            initialTasks = dbAccessor
                .withConnection(Connection::readTaskRecords)
                .map { (taskId, record) ->
                    KeyValue(
                        key = taskId,
                        value = createTaskInfo(
                            dbAccessor = dbAccessor,
                            scope = scope,
                            taskId = taskId,
                            record = record,
                        ),
                    )
                },
        )

        private fun createTaskInfo(
            dbAccessor: DBAccessor,
            scope: CoroutineScope,
            taskId: TaskId,
            record: TaskRecord,
        ): TaskInfo {
            val repository = TaskRepositoryImpl(
                storage = DBTaskStorage(
                    db = dbAccessor,
                    taskId = taskId,
                ),
                scope = scope,
                initial = record,
            )
            return TaskInfo(
                state = repository.state,
                repository = repository,
            )
        }
    }
}

private fun Connection.readTaskRecords(): List<KeyValue<TaskId, TaskRecord>> = prepareStatement(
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
                    KeyValue(
                        key = getString(TasksDBConstants.TaskIdColumn).let(TaskId.stringMapper.direct),
                        value = TaskRecord(
                            isArchived = getInt(TasksDBConstants.IsArchivedColumn).let(DatabaseMappers.isArchived.direct),
                            lastMessage = TaskMessage(
                                timestamp = getLong(MessagesDBConstants.TimestampColumn)
                                    .let(Timestamp.longMapper.direct),
                                kind = getString(MessagesDBConstants.MessageColumn)
                                    .let(::checkNotNull)
                                    .let(DatabaseMappers.messageKind.direct),
                            ),
                        ),
                    )
                }
            }
    }

internal suspend fun DBAccessor.createTask(
    taskId: TaskId,
    messages: NonEmptyList<TaskMessage>,
) {
    withConnection { connection ->
        connection.inTransaction {
            insertTask(taskId)
            messages.forEach { message ->
                insertMessage(
                    taskId = taskId,
                    message = message,
                )
            }
        }
    }
}

private fun Connection.insertTask(taskId: TaskId) {
    prepareStatement(
        """
        INSERT INTO ${TasksDBConstants.TasksTable} (
            ${TasksDBConstants.TaskIdColumn},
            ${TasksDBConstants.IsArchivedColumn}
        )
        VALUES (?, ?)
        """.trimIndent()
    )
        .apply {
            setString(1, taskId.let(TaskId.stringMapper.reverse))
            setInt(2, DatabaseMappers.isArchived.reverse(false))
        }
        .use(PreparedStatement::executeUpdate)
}
