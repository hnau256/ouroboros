package org.hnau.bagent.processor

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.derivedStateFlowOf
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapListReusable

class TasksProcessor(
    scope: CoroutineScope,
    repository: TasksRepository,
    taskProcessor: TaskProcessor,
) {

    init {
        scope.launch {
            repository
                .getTasks()
                .flatMapWithScope(scope) { scope, tasks ->
                    derivedStateFlowOf(scope) {
                        tasks.mapNotNull { (id, activeOrInactiveTask) ->
                            val activeTask = activeOrInactiveTask
                                .takeIf { it.inactiveReason.state != null }
                                ?: return@mapNotNull null
                            KeyValue(
                                key = id,
                                value = activeTask,
                            )
                        }
                    }
                }
                .mapListReusable(
                    scope = scope,
                    extractKey = KeyValue<TaskId, ActiveOrInactiveTaskRepository>::key,
                ) { scope, (id, activeTask) ->
                    scope.launch {
                        val userWaitingReason = taskProcessor.processTask(activeTask.task)
                        activeTask.setTaskInactiveReason(
                            id = id,
                            inactiveReason = InactiveReason.UserWaiting(
                                reason = userWaitingReason,
                            )
                        )
                    }
                }
        }
    }
}