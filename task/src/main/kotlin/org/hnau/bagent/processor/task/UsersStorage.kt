package org.hnau.bagent.processor.task

interface UsersStorage {

    fun getTasksStorage(userId: UserId): TasksStorage
}
