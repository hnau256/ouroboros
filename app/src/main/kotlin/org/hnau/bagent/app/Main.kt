package org.hnau.bagent.app

import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.hnau.bagent.app.utils.toTaskState
import org.hnau.bagent.db.TaskStorage
import org.hnau.bagent.db.UserStorage
import org.hnau.bagent.db.UsersStorage
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dto.task.TaskState
import org.hnau.bagent.llm.KoogLLMProcessor
import org.hnau.bagent.llm.LLMProcessor
import org.hnau.commons.kotlin.coroutines.flow.state.mapListReusable
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import java.io.File

fun main(): Unit = runBlocking {

    val dbAccessor = DBAccessor.create(
        databaseFile = File("db.sqlite") //TODO
    )

    val llmProcessor = KoogLLMProcessor()

    val usersStorage = UsersStorage.create(
        dbAccessor = dbAccessor,
    )

    val tasks = usersStorage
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
                    val state = task
                        .record
                        .mapState(scope) { record ->
                            record
                                .toTaskState(
                                    taskMediator = task,
                                )
                        }
                    scope.launch {
                        state.collectLatest { currentState ->
                            handleTaskState(
                                llmProcessor = llmProcessor,
                                user = user,
                                task = task,
                                state = currentState,
                            )
                        }
                    }
                }
        }
}

private suspend fun handleTaskState(
    llmProcessor: LLMProcessor,
    user: UserStorage,
    task: TaskStorage,
    state: TaskState,
) {
    when (state) {
        is TaskState.LLM -> state.addLLMAnswer(
            llmProcessor.answer(
                config = user.llmConnectionConfig,
                history = task.readMessages(),
            )
        )

        is TaskState.Tools -> TODO()
        is TaskState.User -> TODO()
        TaskState.Archived -> TODO()
    }
}
