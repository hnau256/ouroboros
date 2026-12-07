package org.hnau.bagent.processor

import arrow.core.Either
import arrow.core.NonEmptyList
import arrow.core.left
import arrow.core.right
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.bagent.db.UserStorage
import org.hnau.bagent.db.UsersStorage
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dialog.api.dialogs.DialogsProcessor
import org.hnau.bagent.dialog.impl.createDBDialogsProcessor
import org.hnau.bagent.dto.dialog.UserDialog
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.time.Timestamped
import org.hnau.bagent.dto.user.UserId
import org.hnau.bagent.llm.api.LLM
import org.hnau.bagent.memory.api.MemoryStorage
import org.hnau.bagent.memory.impl.createDBMemoryStorages
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.mapListReusable
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.foldNullable

class UsersProcessor private constructor(
    scope: CoroutineScope,
    private val usersStorage: UsersStorage,
    dialogsProcessor: DialogsProcessor<KeyValue<UserId, UserDialog>>,
    getMemory: (UserId) -> MemoryStorage,
    strings: Strings,
) {

    @Pipe
    interface Dependencies {

        val dbAccessor: DBAccessor

        val llm: LLM

        val strings: Strings

        fun usersStorage(): UsersStorage.Dependencies
    }

    data class Strings(
        val llmNotConfigured: String,
        val userNotFound: String,
        val mainCircleSystemPrompt: String,
        val mainCircleMemory: (old: List<Timestamped<MarkDown>>, new: NonEmptyList<Timestamped<MarkDown>>) -> String,
    )

    val users: StateFlow<Map<UserId, UserProcessor>> = usersStorage
        .users
        .mapListReusable(
            scope = scope,
            extractKey = UserStorage::userId,
        ) { scope, storage ->
            storage.userId to UserProcessor(
                scope = scope,
                storage = storage,
                dialogs = dialogsProcessor
                    .dialogs
                    .mapState(scope) { dialogs ->
                        dialogs
                            .filterKeys { (userId) -> userId == storage.userId }
                            .mapKeys { (key) -> key.value }
                    },
                startNewDialog = { description, initialMessages ->
                    dialogsProcessor.startNewDialog(
                        description = KeyValue(storage.userId, description),
                        initialMessages = initialMessages,
                    )
                },
                memory = getMemory(storage.userId),
                strings = strings,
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
                dialogsProcessor = createDBDialogsProcessor(
                    scope = scope,
                    dbAccessor = dependencies.dbAccessor,
                    descriptionSerializer = KeyValue.serializer(
                        typeSerial0 = UserId.serializer(),
                        typeSerial1 = UserDialog.serializer(),
                    ),
                    llm = dependencies.llm,
                    getLLMConnectionConfig = { (userId, _) ->
                        usersStorage.getLLMConnectionConfig(
                            userId = userId,
                            strings = dependencies.strings,
                        )
                    },
                    getToolsForDialog = { emptyMap() },
                ),
            )
        }

        private fun UsersStorage.getLLMConnectionConfig(
            userId: UserId,
            strings: Strings,
        ): Either<MarkDown, LLMConnectionConfig> = findUser(userId).foldNullable(
            ifNull = { MarkDown(strings.userNotFound).left() },
            ifNotNull = { user ->
                user.llmConnectionConfig.value.foldNullable(
                    ifNull = { MarkDown(strings.llmNotConfigured).left() },
                    ifNotNull = { config -> config.right() },
                )
            },
        )
    }
}
