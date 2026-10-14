package org.hnau.bagent.processor.db

import kotlinx.coroutines.flow.StateFlow
import org.hnau.bagent.processor.TaskInfo
import org.hnau.bagent.processor.db.utils.DBAccessor
import org.hnau.bagent.processor.dto.TaskId
import org.hnau.commons.kotlin.KeyValue

suspend fun DBAccessor.getTasks(): StateFlow<List<KeyValue<TaskId, TaskInfo>>> {

}