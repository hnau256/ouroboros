package org.hnau.bagent.app

import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import org.hnau.bagent.app.utils.HandleTasksDependencies
import org.hnau.bagent.app.utils.handleTasks
import org.hnau.bagent.db.UsersStorage
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.ui.common.UIConstants
import org.hnau.bagent.ui.server.bAgentApiModule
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

    val server = embeddedServer(
        factory = CIO,
        port = UIConstants.port,
    ) {
        bAgentApiModule(
            usersStorage = usersStorage,
        )
    }.apply {
        start()
    }

    try {
        awaitCancellation()
    } finally {
        server.stop()
    }
}

