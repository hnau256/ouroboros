package org.hnau.ouroboros.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.app.utils.server.HandleUIServerDependencies
import org.hnau.ouroboros.app.utils.server.handleUIServer
import org.hnau.ouroboros.db.AsyncsStorageImpl
import org.hnau.ouroboros.db.EventsStorageImpl
import org.hnau.ouroboros.db.MessagesStorageImpl
import org.hnau.ouroboros.db.SettingsStorageImpl
import org.hnau.ouroboros.db.UsersStorageImpl
import org.hnau.ouroboros.db.impl
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.processor.api.UsersProcessor
import org.hnau.ouroboros.processor.api.circle.CircleConfig
import org.hnau.ouroboros.processor.api.storage.AsyncsStorage
import org.hnau.ouroboros.processor.api.storage.MessagesStorage
import org.hnau.ouroboros.processor.api.storage.UsersStorage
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

        @Pipe
        interface WithDBAccessor {

            fun handleServer(
                usersProcessor: UsersProcessor,
            ): HandleUIServerDependencies


            fun messageStorage(): MessagesStorageImpl.Dependencies

            fun asyncStorage(): AsyncsStorageImpl.Dependencies

            fun eventsStorage(): EventsStorageImpl.Dependencies

            fun usersStorage(): UsersStorageImpl.Dependencies
            fun settingsStorage(): SettingsStorageImpl.Dependencies
        }

        fun withDBAccessor(
            dbAccessor: DBAccessor,
        ): WithDBAccessor

        companion object
    }

    internal data class Strings(
        val users: UsersProcessor.Strings = UsersProcessor.Strings(),
    )

    internal suspend fun launch(
        scope: CoroutineScope,
        dependencies: Dependencies,
    ): Nothing {

        val dependenciesWithDBAccessor = dependencies.withDBAccessor(
            dbAccessor = DBAccessor.create(
                databaseFile = dependencies.dbFile,
            )
        )

        val usersProcessor = UsersProcessor.create(
            scope = scope,
            inputs = UsersProcessorImplDependenciesInputs(
                strings = dependencies.strings.users,
                messagesStorage = MessagesStorageImpl(
                    dependencies = dependenciesWithDBAccessor.messageStorage(),
                ).api,
                asyncsStorage = AsyncsStorageImpl(
                    dependencies = dependenciesWithDBAccessor.asyncStorage(),
                ).api,
                eventsStorage = EventsStorageImpl(
                    dependencies = dependenciesWithDBAccessor.eventsStorage(),
                ).api,
                usersStorage = UsersStorageImpl(
                    dependencies = dependenciesWithDBAccessor.usersStorage(),
                ).api,
                settingsStorage = SettingsStorageImpl(
                    dependencies = dependenciesWithDBAccessor.settingsStorage(),
                ).api,
                clock = dependencies.clock,
                circleConfig = dependencies.circleConfig,
            ),
        )

        handleUIServer(
            scope = scope,
            dependencies = dependenciesWithDBAccessor.handleServer(
                usersProcessor = usersProcessor,
            )
        )

        awaitCancellation()
    }
}
