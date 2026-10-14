package org.hnau.bagent.processor

import kotlinx.coroutines.flow.StateFlow

interface ActiveOrInactiveTaskRepository {
    
    val task: TaskRepository

    val inactiveReason: StateFlow<InactiveReason?>

    fun setTaskInactiveReason(
        id: TaskId,
        inactiveReason: InactiveReason?,
    )
}