package org.hnau.bagent.processor

import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.kotlin.KeyValue

interface TasksRepository {

    suspend fun getTasks(): StateFlow<List<KeyValue<TaskId, ActiveOrInactiveTaskRepository>>>
}