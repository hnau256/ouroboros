package org.hnau.ouroboros.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.app.utils.server.HandleUIServerDependencies
import org.hnau.ouroboros.app.utils.server.handleUIServer
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.processor.api.UsersProcessor
import org.hnau.ouroboros.processor.api.circle.CircleConfig
import org.hnau.ouroboros.processor.impl.UsersProcessorImplDependenciesInputs
import org.hnau.ouroboros.processor.impl.create
import java.io.File
import kotlin.time.Clock

internal data object App {

    @Pipe(fromArguments = true)
    internal interface Dependencies {

        val dbFile: File

        val circleConfig: CircleConfig

        val strings: Strings

        val clock: Clock

        fun handleServer(
            dbAccessor: DBAccessor,
            usersProcessor: UsersProcessor,
        ): HandleUIServerDependencies

        companion object
    }

    internal data class Strings(
        val users: UsersProcessor.Strings = UsersProcessor.Strings(),
    )

    internal suspend fun launch(
        scope: CoroutineScope,
        dependencies: Dependencies,
    ): Nothing {

        val dbAccessor = DBAccessor.create(
            databaseFile = dependencies.dbFile,
        )

        val usersProcessor = UsersProcessor.create(
            scope = scope,
            inputs = UsersProcessorImplDependenciesInputs(
                dbAccessor = dbAccessor,
                strings = dependencies.strings.users,
                clock = dependencies.clock,
                circleConfig = dependencies.circleConfig,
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
