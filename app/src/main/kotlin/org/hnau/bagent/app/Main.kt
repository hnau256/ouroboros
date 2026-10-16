package org.hnau.bagent.app

import kotlinx.coroutines.runBlocking
import org.hnau.bagent.llm.LLMProcessorImpl
import org.hnau.bagent.processor.db.DBTasksStorage
import org.hnau.bagent.processor.db.utils.DBAccessor
import org.hnau.bagent.processor.processTasks
import org.hnau.bagent.processor.task.TasksRepository
import org.hnau.bagent.tools.ToolsProcessorImpl
import java.io.File

fun main(): Unit = runBlocking {

    val dbAccessor = DBAccessor.create(
        databaseFile = File("db.sqlite") //TODO
    )

    val tasksRepository = TasksRepository.create(
        storage = DBTasksStorage(dbAccessor),
        scope = this,
    )

    processTasks(
        tasksRepository = tasksRepository,
        llmProcessor = LLMProcessorImpl(),
        toolsProcessor = ToolsProcessorImpl(),
    )
}
