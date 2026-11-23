package org.hnau.bagent.app

import arrow.core.NonEmptyList
import arrow.core.nonEmptyListOf
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.hnau.bagent.app.utils.toTaskState
import org.hnau.bagent.db.TaskStorage
import org.hnau.bagent.db.UserStorage
import org.hnau.bagent.db.UsersStorage
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dto.message.Message
import org.hnau.bagent.dto.task.TaskState
import org.hnau.bagent.i18n.Strings
import org.hnau.bagent.llm.LLMProcessor
import org.hnau.bagent.ui.server.bAgentApiModule
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapListReusable
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.foldNullable
import java.io.File

@Pipe
interface AppDependencies {

    val dbFile: File

    val strings: Strings

    fun llmProcessor(): LLMProcessor.Dependencies

    fun usersStorage(
        dbAccessor: DBAccessor,
    ): UsersStorage.Dependencies

    companion object
}

suspend fun App(
    scope: CoroutineScope,
    dependencies: AppDependencies,
): Nothing {
    val dbAccessor = DBAccessor.create(
        databaseFile = dependencies.dbFile,
    )

    val strings = dependencies.strings
    val llmProcessor = LLMProcessor(
        dependencies = dependencies.llmProcessor()
    )

    val usersStorage = UsersStorage.create(
        dependencies = dependencies.usersStorage(
            dbAccessor = dbAccessor,
        )
    )

    usersStorage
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
                        strings = strings,
                    )
                }
        }

    val server = embeddedServer(
        factory = CIO,
    ).apply {
        application.bAgentApiModule(
            usersStorage = usersStorage,
        )
        start()
    }

    try {
        awaitCancellation()
    } finally {
        server.stop()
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