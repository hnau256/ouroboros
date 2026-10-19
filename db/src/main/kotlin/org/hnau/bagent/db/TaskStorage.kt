package org.hnau.bagent.db

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dto.message.TaskMessage
import org.hnau.bagent.dto.task.TaskId
import org.hnau.bagent.dto.task.TaskRecord
import org.hnau.bagent.dto.task.Timestamp
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.foldBoolean
import java.sql.PreparedStatement

class TaskStorage(
    val dbAccessor: DBAccessor,
    val taskId: TaskId,
    initialRecord: TaskRecord,
): TaskMediator {

    private val accessMutex = Mutex()

    val record: StateFlow<TaskRecord>
        field = initialRecord.toMutableStateFlowAsInitial()

    override suspend fun saveMessage(
        timestamp: Timestamp,
        message: TaskMessage,
    ) {
        accessMutex.withLock {
            dbAccessor.withConnection { connection ->
                connection.prepareStatement(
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
            record.update { record ->
                (record.lastMessage.key == timestamp).foldBoolean(
                    ifTrue = {
                        record.copy(
                            lastMessage = record.lastMessage.copy(
                                value = message
                            )
                        )
                    },
                    ifFalse = { record }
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
