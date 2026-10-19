package org.hnau.bagent.db

import org.hnau.bagent.dto.user.UserId
import org.hnau.bagent.db.utils.DBAccessor

class UserStorage(
    val userId: UserId,
    val tasks: TasksStorage,
) {

    companion object {

        suspend fun create(
            dbAccessor: DBAccessor,
            userId: UserId,
        ): UserStorage = UserStorage(
            userId = userId,
            tasks = TasksStorage.create(
                dbAccessor = dbAccessor,
                userId = userId,
            )
        )
    }

}