package org.hnau.bagent.processor

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.bagent.db.UserStorage
import org.hnau.bagent.db.UsersStorage
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dialog.api.CircleConfig
import org.hnau.bagent.dialog.api.CircleStrings
import org.hnau.bagent.dto.user.UserId
import org.hnau.bagent.memory.api.MemoryStorage
import org.hnau.bagent.memory.impl.createDBMemoryStorages
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapListReusable
import org.hnau.commons.kotlin.coroutines.flow.state.mapState

class UsersProcessor private constructor(
    scope: CoroutineScope,
    private val usersStorage: UsersStorage,
    getMemory: (UserId) -> MemoryStorage,
    private val strings: CircleStrings,
    private val circleConfig: CircleConfig,
) {

    @Pipe
    interface Dependencies {

        val dbAccessor: DBAccessor

        val strings: CircleStrings

        val circleConfig: CircleConfig

        fun usersStorage(): UsersStorage.Dependencies
    }

    val users: StateFlow<Map<UserId, UserProcessor>> = usersStorage
        .users
        .mapListReusable(
            scope = scope,
            extractKey = UserStorage::userId,
        ) { scope, storage ->
            storage.userId to UserProcessor(
                scope = scope,
                storage = storage,
                memory = getMemory(storage.userId),
                strings = strings,
                circleConfig = circleConfig,
            )
        }
        .mapState(scope) { users -> users.toMap() }

    fun findUser(
        userId: UserId,
    ): UserProcessor? = users.value[userId]

    suspend fun createUser(): UserId = usersStorage.createUser()

    companion object {

        suspend fun create(
            scope: CoroutineScope,
            dependencies: Dependencies,
        ): UsersProcessor {
            val usersStorage = UsersStorage.create(
                dependencies = dependencies.usersStorage(),
            )
            return UsersProcessor(
                scope = scope,
                usersStorage = usersStorage,
                getMemory = createDBMemoryStorages(
                    dbAccessor = dependencies.dbAccessor,
                    ownerSerializer = UserId.serializer(),
                ),
                strings = dependencies.strings,
                circleConfig = dependencies.circleConfig,
            )
        }
    }
}
