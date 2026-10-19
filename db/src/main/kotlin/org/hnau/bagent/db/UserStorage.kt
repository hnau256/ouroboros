package org.hnau.bagent.db

import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.user.UserId

class UserStorage(
    val userId: UserId,
    val llmConnectionConfig: LLMConnectionConfig?,
    val tasks: TasksStorage,
) {

    companion object {

        suspend fun create(
            dbAccessor: DBAccessor,
            userId: UserId,
            llmConnectionConfig: LLMConnectionConfig?,
        ): UserStorage = UserStorage(
            userId = userId,
            llmConnectionConfig = llmConnectionConfig,
            tasks = TasksStorage.create(
                dbAccessor = dbAccessor,
                userId = userId,
            ),
        )
    }
}
