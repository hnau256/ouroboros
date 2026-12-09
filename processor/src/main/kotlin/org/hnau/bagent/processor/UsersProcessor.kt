package org.hnau.bagent.processor

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import org.hnau.bagent.db.insertUser
import org.hnau.bagent.db.readUserIds
import org.hnau.bagent.db.settings.Settings
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dialog.api.CircleConfig
import org.hnau.bagent.dialog.api.CircleStrings
import org.hnau.bagent.dto.user.UserId
import org.hnau.bagent.memory.impl.createDBMemoryStorage
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.coroutines.flow.state.mapListReusable
import org.hnau.commons.kotlin.coroutines.flow.state.mapState

class UsersProcessor private constructor(
    scope: CoroutineScope,
    private val dbAccessor: DBAccessor,
    private val strings: CircleStrings,
    private val circleConfig: CircleConfig,
    initialUserIds: List<UserId>,
) {

    @Pipe
    interface Dependencies {

        val dbAccessor: DBAccessor

        val strings: CircleStrings

        val circleConfig: CircleConfig
    }

    private val accessMutex = Mutex()

    private val userIds: MutableStateFlow<List<UserId>> =
        initialUserIds.toMutableStateFlowAsInitial()

    val users: StateFlow<Map<UserId, UserProcessor>> = userIds
        .mapListReusable(
            scope = scope,
            extractKey = { userId -> userId },
        ) { scope, userId ->
            val owner = Json.encodeToString(UserId.serializer(), userId)
            userId to UserProcessor(
                scope = scope,
                createSettings = {
                    Settings.create(
                        dbAccessor = dbAccessor,
                        owner = owner,
                    )
                },
                createMemory = { settings ->
                    createDBMemoryStorage(
                        scope = scope,
                        settings = settings,
                    )
                },
                strings = strings,
                circleConfig = circleConfig,
            )
        }
        .mapState(scope) { users -> users.toMap() }

    fun findUser(
        userId: UserId,
    ): UserProcessor? = users.value[userId]

    suspend fun createUser(): UserId {
        val userId = UserId.new()
        accessMutex.withLock {
            dbAccessor.withConnection { connection ->
                connection.insertUser(
                    userId = userId,
                )
            }
            userIds.update { users -> users + userId }
        }
        return userId
    }

    companion object {

        suspend fun create(
            scope: CoroutineScope,
            dependencies: Dependencies,
        ): UsersProcessor = UsersProcessor(
            scope = scope,
            dbAccessor = dependencies.dbAccessor,
            strings = dependencies.strings,
            circleConfig = dependencies.circleConfig,
            initialUserIds = dependencies
                .dbAccessor
                .withConnection { connection -> connection.readUserIds() },
        )
    }
}
