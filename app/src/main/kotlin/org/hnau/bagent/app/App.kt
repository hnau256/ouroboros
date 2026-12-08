package org.hnau.bagent.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import org.hnau.bagent.app.utils.server.HandleUIServerDependencies
import org.hnau.bagent.app.utils.server.handleUIServer
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dialog.api.CircleConfig
import org.hnau.bagent.dialog.api.CircleStrings
import org.hnau.bagent.i18n.Strings
import org.hnau.bagent.processor.UsersProcessor
import org.hnau.commons.gen.pipe.annotations.Pipe
import java.io.File

@Pipe
interface AppDependencies {

    val dbFile: File

    val strings: Strings

    val circleConfig: CircleConfig

    fun usersProcessor(
        dbAccessor: DBAccessor,
        strings: CircleStrings,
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
            strings = dependencies.strings.processor,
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
