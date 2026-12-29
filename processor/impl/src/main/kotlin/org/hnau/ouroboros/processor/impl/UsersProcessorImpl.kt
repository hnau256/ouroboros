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
import org.hnau.ouroboros.processor.api.storage.EventsStorage
import org.hnau.ouroboros.processor.api.storage.MessagesStorage
import org.hnau.ouroboros.processor.api.storage.UsersStorage
import org.hnau.ouroboros.processor.impl.asciikey.AsciiKeyAllocator
import org.hnau.ouroboros.processor.impl.storage.UserAsyncsStorage
import org.hnau.ouroboros.processor.impl.storage.UserEventsStorage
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

        val eventsStorage: EventsStorage

        val usersStorage: UsersStorage

        val settingsStorage: SettingsStorage

        fun user(
            settings: Settings,
            messagesStorage: UserMessagesStorage,
            asyncsStorage: UserAsyncsStorage,
            eventsStorage: UserEventsStorage,
            asciiKeyAllocator: AsciiKeyAllocator,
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
                    userId = userId,
                    scope = scope,
                    dependencies = dependencies,
                    settings = dependencies.settingsStorage.create(userId),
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
                .mapValues { (val userId = key, val settings = value) ->
                    createUserProcessor(
                        userId = userId,
                        scope = scope,
                        dependencies = dependencies,
                        settings = settings,
                    )
                }
            return UsersProcessorImpl(
                scope = scope,
                dependencies = dependencies,
                initialUsers = initialUsers,
            )
        }

        private suspend fun createUserProcessor(
            userId: UserId,
            scope: CoroutineScope,
            dependencies: Dependencies,
            settings: Settings,
        ): UserProcessor = UserProcessorImpl(
            scope = scope,
            dependencies = dependencies.user(
                settings = settings,
                messagesStorage = dependencies.messagesStorage.bind(userId),
                asyncsStorage = dependencies.asyncsStorage.bind(userId),
                eventsStorage = dependencies.eventsStorage.bind(userId),
                asciiKeyAllocator = AsciiKeyAllocator(
                    lastKey = settings.lastAsciiKey,
                ),
                strings = dependencies.strings.user,
            ),
        ).api
    }
}
