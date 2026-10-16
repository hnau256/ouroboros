package org.hnau.bagent.app

import kotlinx.coroutines.runBlocking
import org.hnau.bagent.llm.LLMProcessorImpl
import org.hnau.bagent.processor.db.DBUsersStorage
import org.hnau.bagent.processor.db.utils.DBAccessor
import org.hnau.bagent.processor.processTasks
import org.hnau.bagent.processor.task.TasksRepository
import org.hnau.bagent.processor.task.UserId
import org.hnau.bagent.tools.ToolsProcessorImpl
import java.io.File

fun main(): Unit = runBlocking {

    val dbAccessor = DBAccessor.create(
        databaseFile = File("db.sqlite") //TODO
    )

    val tasksRepository = TasksRepository.create(
        storage = DBUsersStorage(dbAccessor).getTasksStorage(UserId.new()), //TODO
        scope = this,
    )

    processTasks(
        tasksRepository = tasksRepository,
        llmProcessor = LLMProcessorImpl(),
        toolsProcessor = ToolsProcessorImpl(),
    )
}
