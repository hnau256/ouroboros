package org.hnau.ouroboros.processor.impl

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.db.insertUser
import org.hnau.ouroboros.db.settings.Settings
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.processor.api.UserProcessor
import org.hnau.ouroboros.processor.api.UsersProcessor
import org.hnau.ouroboros.processor.impl.async.AsyncRegistry
import org.hnau.ouroboros.processor.impl.circle.MailboxImpl

internal class UsersProcessorImpl private constructor(
    private val scope: CoroutineScope,
    private val dependencies: Dependencies,
    initialUsers: Map<UserId, UserProcessor>,
) {

    @Pipe(fromInputs = true)
    internal interface Dependencies {

        val dbAccessor: DBAccessor

        val strings: UsersProcessor.Strings

        fun asyncRegistryFactory(
            userId: UserId,
        ): AsyncRegistry.Factory.Dependencies

        fun mailboxFactory(
            userId: UserId,
        ): MailboxImpl.Factory.Dependencies

        fun user(
            settings: Settings,
            asyncRegistryFactory: AsyncRegistry.Factory,
            mailboxFactory: MailboxImpl.Factory,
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
                    mailboxFactory = MailboxImpl.Factory.create(
                        dependencies = dependencies.mailboxFactory(userId),
                        initialMessages = emptyList(),
                    ),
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
            val initialUsers = Settings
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
                        mailboxFactory = MailboxImpl.Factory.readInitialMessagesAndCreate(
                            dependencies = dependencies.mailboxFactory(userId),
                        ),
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
            asyncRegistryFactory: AsyncRegistry.Factory,
            mailboxFactory: MailboxImpl.Factory,
        ): UserProcessor = UserProcessorImpl(
            scope = scope,
            dependencies = dependencies.user(
                settings = settings,
                asyncRegistryFactory = asyncRegistryFactory,
                mailboxFactory = mailboxFactory,
                strings = dependencies.strings.user,
            ),
        ).api
    }
}
