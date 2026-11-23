package org.hnau.bagent.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import org.hnau.bagent.app.utils.server.HandleUIServerDependencies
import org.hnau.bagent.app.utils.server.handleUIServer
import org.hnau.bagent.app.utils.tasks.HandleTasksDependencies
import org.hnau.bagent.app.utils.tasks.handleTasks
import org.hnau.bagent.db.UsersStorage
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.commons.gen.pipe.annotations.Pipe
import java.io.File

@Pipe
interface AppDependencies {

    val dbFile: File

    fun usersStorage(
        dbAccessor: DBAccessor,
    ): UsersStorage.Dependencies

    fun handleTasks(
        usersStorage: UsersStorage,
    ): HandleTasksDependencies

    fun handleServer(
        dbAccessor: DBAccessor,
        usersStorage: UsersStorage,
    ): HandleUIServerDependencies

    companion object
}

suspend fun App(
    scope: CoroutineScope,
    dependencies: AppDependencies,
): Nothing {

    val dbAccessor = DBAccessor.create(
        databaseFile = dependencies.dbFile,
    )

    val usersStorage = UsersStorage.create(
        dependencies = dependencies.usersStorage(
            dbAccessor = dbAccessor,
        )
    )

    handleTasks(
        scope = scope,
        dependencies = dependencies.handleTasks(
            usersStorage = usersStorage,
        ),
    )

    handleUIServer(
        scope = scope,
        dependencies = dependencies.handleServer(
            dbAccessor = dbAccessor,
            usersStorage = usersStorage,
        )
    )

    awaitCancellation()
}

