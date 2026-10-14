package org.hnau.bagent.processor

interface TaskProcessor {

    suspend fun processTask(
        task: TaskRepository,
    ): UserWaitingReason
}