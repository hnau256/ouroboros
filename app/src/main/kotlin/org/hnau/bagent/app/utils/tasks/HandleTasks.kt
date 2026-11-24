package org.hnau.bagent.app.utils.tasks

import arrow.core.NonEmptyList
import arrow.core.nonEmptyListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.hnau.bagent.db.TaskStorage
import org.hnau.bagent.db.UserStorage
import org.hnau.bagent.db.UsersStorage
import org.hnau.bagent.db.toTaskState
import org.hnau.bagent.dto.message.Message
import org.hnau.bagent.dto.task.TaskState
import org.hnau.bagent.i18n.Strings
import org.hnau.bagent.llm.LLMProcessor
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapListReusable
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.foldNullable

@Pipe
interface HandleTasksDependencies {

    val strings: Strings

    val usersStorage: UsersStorage

    fun llmProcessor(): LLMProcessor.Dependencies
}

internal fun handleTasks(
    scope: CoroutineScope,
    dependencies: HandleTasksDependencies,
) {

    val llmProcessor = LLMProcessor(
        dependencies = dependencies.llmProcessor()
    )

    dependencies
        .usersStorage
        .users
        .mapListReusable(
            scope = scope,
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
                        strings = dependencies.strings,
                    )
                }
        }
}

private fun CoroutineScope.observeTask(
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
                                history = task.readMessages().first(),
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