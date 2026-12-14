package org.hnau.bagent.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import org.hnau.bagent.app.utils.server.HandleUIServerDependencies
import org.hnau.bagent.app.utils.server.handleUIServer
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.processor.circle.CircleConfig
import org.hnau.bagent.processor.UsersProcessor
import org.hnau.bagent.processor.circle.tool.ISO8601Description
import org.hnau.commons.gen.pipe.annotations.Pipe
import java.io.File

data object App {

    @Pipe(fromArguments = true)
    interface Dependencies {

        val dbFile: File

        val strings: Strings

        val circleConfig: CircleConfig

        fun usersProcessor(
            strings: UsersProcessor.Strings,
            dbAccessor: DBAccessor,
            isO8601Description: ISO8601Description,
        ): UsersProcessor.Dependencies

        fun handleServer(
            dbAccessor: DBAccessor,
            usersProcessor: UsersProcessor,
        ): HandleUIServerDependencies

        companion object
    }

    data class Strings(
        val isO8601Description: ISO8601Description = ISO8601Description.default,
        val usersProcessor: UsersProcessor.Strings = UsersProcessor.Strings(),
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
                strings = dependencies.strings.usersProcessor,
                isO8601Description = dependencies.strings.isO8601Description,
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
