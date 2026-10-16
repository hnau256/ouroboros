package org.hnau.bagent.processor

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.bagent.processor.task.TaskId
import org.hnau.bagent.processor.task.TaskInfo
import org.hnau.bagent.processor.task.TaskRepository
import org.hnau.bagent.processor.task.TaskState
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.derivedStateFlowOf
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapListReusable

inline fun <R> StateFlow<List<KeyValue<TaskId, TaskInfo>>>.handleTasksStates(
    scope: CoroutineScope,
    crossinline handleState: (CoroutineScope, TaskState, TaskRepository) -> R,
): StateFlow<List<R>> = this
    .flatMapWithScope(scope) { scope, tasks ->
        derivedStateFlowOf(scope) {
            tasks.map { idWithTask ->
                idWithTask.map { info ->
                    info.state.state to info.repository
                }
            }
        }
    }
    .mapListReusable(
        scope = scope,
        extractKey = KeyValue<TaskId, Pair<TaskState, TaskRepository>>::key,
    ) { scope, (_, stateWithRepository) ->
        val (state, repository) = stateWithRepository
        handleState(scope, state, repository)
    }
