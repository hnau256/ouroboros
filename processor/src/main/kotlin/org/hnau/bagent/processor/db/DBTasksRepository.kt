package org.hnau.bagent.processor.db

import arrow.core.NonEmptyList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.hnau.bagent.processor.db.utils.DBAccessor
import org.hnau.bagent.processor.db.utils.buildList
import org.hnau.bagent.processor.message.TaskMessage
import org.hnau.bagent.processor.task.TaskId
import org.hnau.bagent.processor.task.TaskInfo
import org.hnau.bagent.processor.task.TaskRecord
import org.hnau.bagent.processor.task.TaskRepositoryImpl
import org.hnau.bagent.processor.task.TasksRepository
import org.hnau.bagent.processor.task.Timestamp
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.ifNull
import java.sql.Connection

class DBTasksRepository(
    initialTasks: List<KeyValue<TaskId, TaskInfo>>,
) : TasksRepository {

    override val tasks: StateFlow<List<KeyValue<TaskId, TaskInfo>>> =
        MutableStateFlow(initialTasks)

    override suspend fun createNewTask(
        initialMessages: NonEmptyList<TaskMessage.Kind.Request>,
    ) {
        TODO("Not yet implemented")
    }

    companion object {

        suspend fun create(
            scope: CoroutineScope,
            dbAccessor: DBAccessor,
        ): DBTasksRepository {

            val initialTasks: List<KeyValue<TaskId, TaskInfo>> = dbAccessor
                .withConnection(::readTaskRecords)
                .map { record ->
                    val repository = TaskRepositoryImpl(
                        storage = DBTaskStorage(
                            db = dbAccessor,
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

            return DBTasksRepository(
                initialTasks = initialTasks,
            )
        }

        private fun readTaskRecords(
            connection: Connection,
        ): List<TaskRecord> = connection
            .prepareStatement(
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
                                id = getString(TasksDBConstants.TaskIdColumn).let(TaskId.stringMapper.direct),
                                isArchived = getInt(TasksDBConstants.IsArchivedColumn).let(
                                    DatabaseMappers.isArchived.direct
                                ),
                                lastMessage = run {
                                    TaskMessage(
                                        timestamp = getLong(MessagesDBConstants.TimestampColumn)
                                            .takeUnless { wasNull() }
                                            .ifNull { return@run null }
                                            .let(Timestamp.longMapper.direct),
                                        kind = getString(MessagesDBConstants.MessageColumn)
                                            .let(::checkNotNull)
                                            .let(DatabaseMappers.messageKind.direct),
                                    )
                                },
                            )
                        }
                    }
            }

    }
}

