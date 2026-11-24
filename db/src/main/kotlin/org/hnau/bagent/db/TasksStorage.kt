package org.hnau.bagent.db

import arrow.core.NonEmptyList
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.db.utils.buildList
import org.hnau.bagent.db.utils.inTransaction
import org.hnau.bagent.dto.message.TaskMessage
import org.hnau.bagent.dto.task.TaskId
import org.hnau.bagent.dto.task.TaskRecord
import org.hnau.bagent.dto.task.TaskTitle
import org.hnau.bagent.dto.task.Timestamp
import org.hnau.bagent.dto.user.UserId
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import java.sql.Connection
import java.sql.PreparedStatement

class TasksStorage(
    private val dependencies: Dependencies,
    initialTasks: List<TaskStorage>,
) {

    @Pipe
    interface Dependencies {

        val dbAccessor: DBAccessor

        val userId: UserId

        fun task(
            taskId: TaskId,
        ): TaskStorage.Dependencies
    }

    private val accessMutex = Mutex()

    val tasks: StateFlow<List<TaskStorage>>
        field = initialTasks.toMutableStateFlowAsInitial()

    suspend fun createTask(
        title: TaskTitle,
        initialMessages: NonEmptyList<KeyValue<Timestamp, TaskMessage>>,
    ): TaskId {

        val taskId: TaskId = TaskId.new()

        val taskStorage = TaskStorage(
            dependencies = dependencies.task(
                taskId = taskId,
            ),
            initialRecord = TaskRecord(
                title = title,
                isArchived = false,
                lastMessage = initialMessages.maxBy(KeyValue<Timestamp, *>::key)
            )
        )

        accessMutex.withLock {
            dependencies
                .dbAccessor
                .withConnection { connection ->

                    connection.inTransaction {

                        insertTask(
                            taskId = taskId,
                            title = title,
                        )

                        initialMessages.forEach { (timestamp, message) ->
                            saveMessage(
                                taskId = taskId,
                                timestamp = timestamp,
                                message = message,
                            )
                        }
                    }

                    tasks.update { tasks ->
                        tasks + taskStorage
                    }
                }
        }
        return taskId
    }

    private fun Connection.insertTask(
        taskId: TaskId,
        title: TaskTitle,
    ) {
        prepareStatement(
            """
        INSERT INTO ${TasksDBConstants.TasksTable} (
            ${TasksDBConstants.TaskIdColumn},
            ${TasksDBConstants.UserIdColumn},
            ${TasksDBConstants.TitleColumn},
            ${TasksDBConstants.IsArchivedColumn}
        )
        VALUES (?, ?, ?, ?)
        """.trimIndent()
        )
            .apply {
                setString(1, taskId.let(TaskId.stringMapper.reverse))
                setString(2, dependencies.userId.let(UserId.stringMapper.reverse))
                setString(3, title.let(TaskTitle.stringMapper.reverse))
                setInt(4, DatabaseMappers.isArchived.reverse(false))
            }
            .use(PreparedStatement::executeUpdate)
    }

    companion object {

        suspend fun create(
            dependencies: Dependencies,
        ): TasksStorage = TasksStorage(
            dependencies = dependencies,
            initialTasks = dependencies
                .dbAccessor
                .withConnection { connection ->
                    connection
                        .readTaskRecords(dependencies.userId)
                        .map { (taskId, initialTaskRecord) ->
                            TaskStorage(
                                initialRecord = initialTaskRecord,
                                dependencies = dependencies.task(
                                    taskId = taskId,
                                )
                            )
                        }

                },
        )

        private fun Connection.readTaskRecords(
            userId: UserId,
        ): List<KeyValue<TaskId, TaskRecord>> = prepareStatement(
            """
                SELECT t.${TasksDBConstants.TaskIdColumn}, t.${TasksDBConstants.TitleColumn}, t.${TasksDBConstants.IsArchivedColumn},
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
                                    title = getString(TasksDBConstants.TitleColumn).let(TaskTitle.stringMapper.direct),
                                    isArchived = getInt(TasksDBConstants.IsArchivedColumn).let(
                                        DatabaseMappers.isArchived.direct
                                    ),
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

    }
}