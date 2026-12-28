package org.hnau.ouroboros.processor.impl

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.db.SettingsStorage
import org.hnau.ouroboros.db.settings.Settings
import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.processor.api.UserProcessor
import org.hnau.ouroboros.processor.api.UsersProcessor
import org.hnau.ouroboros.processor.api.storage.AsyncsStorage
import org.hnau.ouroboros.processor.api.storage.MessagesStorage
import org.hnau.ouroboros.processor.api.storage.UsersStorage
import org.hnau.ouroboros.processor.impl.storage.UserAsyncsStorage
import org.hnau.ouroboros.processor.impl.storage.UserMessagesStorage
import org.hnau.ouroboros.processor.impl.storage.bind

internal class UsersProcessorImpl private constructor(
    private val scope: CoroutineScope,
    private val dependencies: Dependencies,
    initialUsers: Map<UserId, UserProcessor>,
) {

    @Pipe(fromInputs = true)
    internal interface Dependencies {

        val strings: UsersProcessor.Strings

        val messagesStorage: MessagesStorage

        val asyncsStorage: AsyncsStorage

        val usersStorage: UsersStorage

        val settingsStorage: SettingsStorage

        fun user(
            settings: Settings,
            messagesStorage: UserMessagesStorage,
            asyncsStorage: UserAsyncsStorage,
            strings: UserProcessor.Strings,
        ): UserProcessorImpl.Dependencies
    }

    private val accessMutex = Mutex()

    private val mutableUsers: MutableStateFlow<Map<UserId, UserProcessor>> =
        MutableStateFlow(initialUsers)

    private val users = mutableUsers.asStateFlow()

    val api: UsersProcessor = UsersProcessor(
        users = users,
        findUser = { userId -> users.value[userId] },
        createUser = {
            val userId = UserId.new()
            accessMutex.withLock {
                dependencies.usersStorage.insert(userId)
                val user = createUserProcessor(
                    scope = scope,
                    dependencies = dependencies,
                    settings = dependencies.settingsStorage.create(userId),
                    messagesStorage = dependencies.messagesStorage.bind(userId),
                    asyncsStorage = dependencies.asyncsStorage.bind(userId),
                )
                mutableUsers.update { users -> users + (userId to user) }
            }
            userId
        },
    )

    companion object {

        internal suspend fun create(
            scope: CoroutineScope,
            inputs: UsersProcessorImplDependenciesInputs,
        ): UsersProcessorImpl {
            val dependencies = inputs.toUsersProcessorImplDependencies()
            val initialUsers = dependencies
                .settingsStorage
                .createAll()
                .mapValues { entry ->
                    val userId = entry.key
                    val settings = entry.value
                    createUserProcessor(
                        scope = scope,
                        dependencies = dependencies,
                        settings = settings,
                        messagesStorage = dependencies.messagesStorage.bind(userId),
                        asyncsStorage = dependencies.asyncsStorage.bind(userId),
                    )
                }
            return UsersProcessorImpl(
                scope = scope,
                dependencies = dependencies,
                initialUsers = initialUsers,
            )
        }

        private fun createUserProcessor(
            scope: CoroutineScope,
            dependencies: Dependencies,
            settings: Settings,
            messagesStorage: UserMessagesStorage,
            asyncsStorage: UserAsyncsStorage,
        ): UserProcessor = UserProcessorImpl(
            scope = scope,
            dependencies = dependencies.user(
                settings = settings,
                messagesStorage = messagesStorage,
                asyncsStorage = asyncsStorage,
                strings = dependencies.strings.user,
            ),
        ).api
    }
}
