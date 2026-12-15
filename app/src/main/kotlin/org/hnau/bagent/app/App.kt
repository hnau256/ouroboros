package org.hnau.bagent.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import org.hnau.bagent.app.utils.server.HandleUIServerDependencies
import org.hnau.bagent.app.utils.server.handleUIServer
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.processor.UsersProcessor
import org.hnau.bagent.processor.circle.CircleConfig
import org.hnau.commons.gen.pipe.annotations.Pipe
import java.io.File

data object App {

    @Pipe(fromArguments = true)
    interface Dependencies {

        val dbFile: File

        val circleConfig: CircleConfig

        fun usersProcessor(
            dbAccessor: DBAccessor,
        ): UsersProcessor.Dependencies

        fun handleServer(
            dbAccessor: DBAccessor,
            usersProcessor: UsersProcessor,
        ): HandleUIServerDependencies

        companion object
    }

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
