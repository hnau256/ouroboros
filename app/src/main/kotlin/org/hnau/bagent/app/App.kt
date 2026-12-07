package org.hnau.bagent.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import org.hnau.bagent.app.utils.server.HandleUIServerDependencies
import org.hnau.bagent.app.utils.server.handleUIServer
import org.hnau.bagent.db.UsersStorage
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.i18n.Strings
import org.hnau.bagent.llm.api.LLM
import org.hnau.bagent.llm.impl.KoogLLM
import org.hnau.commons.gen.pipe.annotations.Pipe
import java.io.File

@Pipe
interface AppDependencies {

    val dbFile: File

    val strings: Strings

    fun koogLLM(
        strings: KoogLLM.Strings,
    ): KoogLLM.Dependencies

    fun usersStorage(
        dbAccessor: DBAccessor,
    ): UsersStorage.Dependencies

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

    val llm: LLM = KoogLLM(
        dependencies = dependencies.koogLLM(
            strings = dependencies.strings.koog,
        ),
    )

    val dbAccessor = DBAccessor.create(
        databaseFile = dependencies.dbFile,
    )

    val usersStorage = UsersStorage.create(
        dependencies = dependencies.usersStorage(
            dbAccessor = dbAccessor,
        )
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

