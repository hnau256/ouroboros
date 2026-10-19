package org.hnau.bagent.db

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dto.user.UserId
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial

class UsersStorage(
    private val dbAccessor: DBAccessor,
    initialUsers: List<UserStorage>,
) {

    private val accessMutex = Mutex()

    val users: StateFlow<List<UserStorage>>
        field = initialUsers.toMutableStateFlowAsInitial()

    suspend fun createUser(): UserId {
        val userId = UserId.new()
        accessMutex.withLock {

            val userStorage = UserStorage.create(
                dbAccessor = dbAccessor,
                userId = userId,
            )

            dbAccessor.withConnection {
                //TODO save user to db
            }

            users.update { users ->
                users + userStorage
            }
        }
        return userId
    }

    companion object {

        suspend fun create(
            dbAccessor: DBAccessor,
        ): UsersStorage = UsersStorage(
            dbAccessor = dbAccessor,
            initialUsers = emptyList<UserId>() //TODO read users list from db
                .let { userIds ->
                    coroutineScope {
                        userIds
                            .map { userId ->
                                async {
                                    UserStorage.create(
                                        dbAccessor = dbAccessor,
                                        userId = userId,
                                    )
                                }
                            }
                            .awaitAll()
                    }
                }

        )
    }
}
