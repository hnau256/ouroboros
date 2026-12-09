package org.hnau.bagent.processor

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.hnau.bagent.db.insertUser
import org.hnau.bagent.db.readUsersWithSettings
import org.hnau.bagent.db.settings.Settings
import org.hnau.bagent.db.settings.UserSettingsColumnValues
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dto.user.UserId
import org.hnau.commons.gen.pipe.annotations.Pipe

class UsersProcessor private constructor(
    private val scope: CoroutineScope,
    private val dependencies: Dependencies,
    initialUsers: Map<UserId, UserProcessor>,
) {

    @Pipe
    interface Dependencies {

        val dbAccessor: DBAccessor

        fun user(
            settings: Settings,
        ): UserProcessor.Dependencies
    }

    private val accessMutex = Mutex()

    private val mutableUsers: MutableStateFlow<Map<UserId, UserProcessor>> =
        MutableStateFlow(initialUsers)

    val users: StateFlow<Map<UserId, UserProcessor>> = mutableUsers.asStateFlow()

    fun findUser(
        userId: UserId,
    ): UserProcessor? = users.value[userId]

    suspend fun createUser(): UserId {
        val userId = UserId.new()
        accessMutex.withLock {
            dependencies.dbAccessor.withConnection { connection ->
                connection.insertUser(
                    userId = userId,
                )
            }
            val user = createUserProcessor(
                scope = scope,
                dependencies = dependencies,
                userId = userId,
                settingsValues = UserSettingsColumnValues.create { null },
            )
            mutableUsers.update { users -> users + (userId to user) }
        }
        return userId
    }

    companion object {

        suspend fun create(
            scope: CoroutineScope,
            dependencies: Dependencies,
        ): UsersProcessor {
            val usersWithSettings = dependencies
                .dbAccessor
                .withConnection { connection -> connection.readUsersWithSettings() }
            val users = usersWithSettings.associate { userWithSettings ->
                userWithSettings.userId to createUserProcessor(
                    scope = scope,
                    dependencies = dependencies,
                    userId = userWithSettings.userId,
                    settingsValues = userWithSettings.settingsValues,
                )
            }
            return UsersProcessor(
                scope = scope,
                dependencies = dependencies,
                initialUsers = users,
            )
        }

        private fun createUserProcessor(
            scope: CoroutineScope,
            dependencies: Dependencies,
            userId: UserId,
            settingsValues: UserSettingsColumnValues<String?>,
        ): UserProcessor = UserProcessor(
            scope = scope,
            dependencies = dependencies.user(
                settings = Settings.create(
                    userId = userId,
                    dbAccessor = dependencies.dbAccessor,
                    valuesFromDB = settingsValues,
                ),
            ),
        )
    }
}
