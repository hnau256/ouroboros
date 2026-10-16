package org.hnau.bagent.processor.task

import arrow.core.NonEmptyList
import arrow.core.nonEmptyListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.hnau.bagent.processor.message.TaskMessage
import org.hnau.commons.kotlin.KeyValue

class TasksRepository private constructor(
    private val storage: TasksStorage,
    private val scope: CoroutineScope,
    initialTasks: List<KeyValue<TaskId, TaskInfo>>,
) {

    private val tasksFlow = MutableStateFlow(initialTasks)

    val tasks: StateFlow<List<KeyValue<TaskId, TaskInfo>>> = tasksFlow

    suspend fun createNewTask(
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
        storage.createTask(
            taskId = taskId,
            messages = messages,
        )
        tasksFlow.update { tasks ->
            tasks + KeyValue(
                key = taskId,
                value = createTaskInfo(
                    storage = storage,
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
            storage: TasksStorage,
            scope: CoroutineScope,
        ): TasksRepository = TasksRepository(
            storage = storage,
            scope = scope,
            initialTasks = storage
                .getTaskRecords()
                .map { (taskId, record) ->
                    KeyValue(
                        key = taskId,
                        value = createTaskInfo(
                            storage = storage,
                            scope = scope,
                            taskId = taskId,
                            record = record,
                        ),
                    )
                },
        )

        private fun createTaskInfo(
            storage: TasksStorage,
            scope: CoroutineScope,
            taskId: TaskId,
            record: TaskRecord,
        ): TaskInfo {
            val repository = TaskRepository(
                storage = storage.getTaskStorage(taskId),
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
