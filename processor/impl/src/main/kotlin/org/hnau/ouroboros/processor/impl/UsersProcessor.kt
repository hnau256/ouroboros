package org.hnau.ouroboros.processor.impl

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.db.insertUser
import org.hnau.ouroboros.db.settings.Settings
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.processor.impl.async.AsyncRegistry
import org.hnau.ouroboros.processor.impl.circle.Mailbox

class UsersProcessor private constructor(
    private val scope: CoroutineScope,
    private val dependencies: Dependencies,
    initialUsers: Map<UserId, UserProcessor>,
) {

    @Pipe
    interface Dependencies {

        val dbAccessor: DBAccessor

        val strings: Strings

        fun asyncRegistryFactory(
            userId: UserId,
        ): AsyncRegistry.Factory.Dependencies

        fun mailboxFactory(
            userId: UserId,
        ): Mailbox.Factory.Dependencies

        fun user(
            settings: Settings,
            asyncRegistryFactory: AsyncRegistry.Factory,
            mailboxFactory: Mailbox.Factory,
            strings: UserProcessor.Strings,
        ): UserProcessor.Dependencies
    }

    data class Strings(
        internal val user: UserProcessor.Strings = UserProcessor.Strings(),
    )

    private val accessMutex = Mutex()

    private val mutableUsers: MutableStateFlow<Map<UserId, UserProcessor>> =
        MutableStateFlow(initialUsers)

    internal val users: StateFlow<Map<UserId, UserProcessor>> = mutableUsers.asStateFlow()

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
                settings = Settings.create(
                    userId = userId,
                    dbAccessor = dependencies.dbAccessor,
                ),
                asyncRegistryFactory = AsyncRegistry.Factory.create(
                    dependencies = dependencies.asyncRegistryFactory(userId),
                    initialAsyncs = emptyList(),
                ),
                mailboxFactory = Mailbox.Factory.create(
                    dependencies = dependencies.mailboxFactory(userId),
                    initialMessages = emptyList(),
                ),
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
            val users = Settings
                .createAll(dependencies.dbAccessor)
                .mapValues { entry ->
                    val userId = entry.key
                    val settings = entry.value
                    createUserProcessor(
                        scope = scope,
                        dependencies = dependencies,
                        settings = settings,
                        asyncRegistryFactory = AsyncRegistry.Factory.readInitialAsyncsAndCreate(
                            dependencies = dependencies.asyncRegistryFactory(userId),
                        ),
                        mailboxFactory = Mailbox.Factory.readInitialMessagesAndCreate(
                            dependencies = dependencies.mailboxFactory(userId),
                        ),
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
            settings: Settings,
            asyncRegistryFactory: AsyncRegistry.Factory,
            mailboxFactory: Mailbox.Factory,
        ): UserProcessor = UserProcessor(
            scope = scope,
            dependencies = dependencies.user(
                settings = settings,
                asyncRegistryFactory = asyncRegistryFactory,
                mailboxFactory = mailboxFactory,
                strings = dependencies.strings.user,
            ),
        )
    }
}
