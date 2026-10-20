package org.hnau.bagent.app

import arrow.core.NonEmptyList
import arrow.core.nonEmptyListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.hnau.bagent.app.utils.toTaskState
import org.hnau.bagent.db.TaskStorage
import org.hnau.bagent.db.UserStorage
import org.hnau.bagent.db.UsersStorage
import org.hnau.bagent.db.impl
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dto.message.Message
import org.hnau.bagent.dto.task.TaskState
import org.hnau.bagent.i18n.Strings
import org.hnau.bagent.llm.LLMProcessor
import org.hnau.bagent.llm.impl
import org.hnau.commons.kotlin.coroutines.flow.state.mapListReusable
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.foldNullable
import java.io.File

fun main(): Unit = runBlocking {

    val dbAccessor = DBAccessor.create(
        databaseFile = File("db.sqlite") //TODO
    )

    val strings = Strings()
    val llmProcessor = LLMProcessor(
        dependencies = LLMProcessor.Dependencies.impl(
            strings = strings,
        )
    )

    val usersStorage = UsersStorage.create(
        dependencies = UsersStorage.Dependencies.impl(
            dbAccessor = dbAccessor,
        )
    )

    usersStorage
        .users
        .mapListReusable(
            scope = this,
            extractKey = UserStorage::userId,
        ) { scope, user ->
            user
                .tasks
                .tasks
                .mapListReusable(
                    scope = scope,
                    extractKey = TaskStorage::taskId,
                ) { scope, task ->
                    scope.observeTask(
                        llmProcessor = llmProcessor,
                        task = task,
                        user = user,
                        strings = strings,
                    )
                }
        }
}

internal fun CoroutineScope.observeTask(
    llmProcessor: LLMProcessor,
    task: TaskStorage,
    user: UserStorage,
    strings: Strings,
) {
    val state = task
        .record
        .mapState(this) { record ->
            record.toTaskState(
                taskMediator = task,
            )
        }
    launch {
        state.collectLatest { taskState ->
            handleTaskState(
                llmProcessor = llmProcessor,
                task = task,
                user = user,
                strings = strings,
                state = taskState,
            )
        }
    }
}

private suspend fun handleTaskState(
    llmProcessor: LLMProcessor,
    task: TaskStorage,
    user: UserStorage,
    strings: Strings,
    state: TaskState,
) {
    when (state) {
        is TaskState.LLM -> user
            .llmConnectionConfig
            .collectLatest { config ->
                state.addLLMAnswer(
                    config.foldNullable(
                        ifNull = {
                            noConfigAnswer(
                                strings = strings,
                            )
                        },
                        ifNotNull = { config ->
                            llmProcessor.answer(
                                config = config,
                                history = task.readMessages(),
                            )
                        }
                    )
                )
            }

        is TaskState.Tools -> TODO()
        is TaskState.User -> Unit
        TaskState.Archived -> Unit
    }
}

private fun noConfigAnswer(
    strings: Strings,
): NonEmptyList<TaskState.LLM.Part> = nonEmptyListOf(
    TaskState.LLM.Part.Text(
        message = Message(strings.llmNotConfigured),
    )
)
