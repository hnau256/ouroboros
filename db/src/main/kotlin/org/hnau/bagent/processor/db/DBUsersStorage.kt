package org.hnau.bagent.processor.db

import org.hnau.bagent.processor.db.utils.DBAccessor
import org.hnau.bagent.processor.task.TasksStorage
import org.hnau.bagent.processor.task.UserId
import org.hnau.bagent.processor.task.UsersStorage

class DBUsersStorage(
    private val dbAccessor: DBAccessor,
) : UsersStorage {

    override fun getTasksStorage(userId: UserId): TasksStorage = DBTasksStorage(
        dbAccessor = dbAccessor,
        userId = userId,
    )
}
