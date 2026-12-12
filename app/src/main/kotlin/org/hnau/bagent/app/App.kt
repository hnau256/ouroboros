package org.hnau.bagent.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import org.hnau.bagent.app.utils.server.HandleUIServerDependencies
import org.hnau.bagent.app.utils.server.handleUIServer
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.processor.circle.CircleConfig
import org.hnau.bagent.i18n.CircleStrings
import org.hnau.bagent.i18n.Strings
import org.hnau.bagent.processor.UsersProcessor
import org.hnau.commons.gen.pipe.annotations.Pipe
import java.io.File

@Pipe(fromArguments = true)
interface AppDependencies {

    val dbFile: File

    val strings: Strings

    val circleConfig: CircleConfig

    fun usersProcessor(
        circleStrings: CircleStrings,
        dbAccessor: DBAccessor,
    ): UsersProcessor.Dependencies

    fun handleServer(
        dbAccessor: DBAccessor,
        usersProcessor: UsersProcessor,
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

    val usersProcessor = UsersProcessor.create(
        scope = scope,
        dependencies = dependencies.usersProcessor(
            dbAccessor = dbAccessor,
            circleStrings = dependencies.strings.circle,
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
