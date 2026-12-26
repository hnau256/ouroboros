package org.hnau.ouroboros.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.app.utils.server.HandleUIServerDependencies
import org.hnau.ouroboros.app.utils.server.handleUIServer
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.processor.UsersProcessor
import org.hnau.ouroboros.processor.circle.CircleConfig
import java.io.File

data object App {

    @Pipe(fromArguments = true)
    interface Dependencies {

        val dbFile: File

        val circleConfig: CircleConfig

        val strings: Strings

        fun usersProcessor(
            dbAccessor: DBAccessor,
            strings: UsersProcessor.Strings,
        ): UsersProcessor.Dependencies

        fun handleServer(
            dbAccessor: DBAccessor,
            usersProcessor: UsersProcessor,
        ): HandleUIServerDependencies

        companion object
    }

    data class Strings(
        val users: UsersProcessor.Strings = UsersProcessor.Strings(),
    )

    suspend fun launch(
        scope: CoroutineScope,
        dependencies: Dependencies,
    ): Nothing {

        val dbAccessor = DBAccessor.create(
            databaseFile = dependencies.dbFile,
        )

        val usersProcessor = UsersProcessor.create(
            scope = scope,
            dependencies = dependencies.usersProcessor(
                dbAccessor = dbAccessor,
                strings = dependencies.strings.users,
            ),
        )

        handleUIServer(
            scope = scope,
            dependencies = dependencies.handleServer(
                dbAccessor = dbAccessor,
                usersProcessor = usersProcessor,
            )
        )

        awaitCancellation()
    }
}
