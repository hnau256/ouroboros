package org.hnau.ouroboros.db

import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.db.settings.Settings
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.dto.user.UserId

data class SettingsStorage(
    val createAll: suspend () -> Map<UserId, Settings>,
    val create: suspend (userId: UserId) -> Settings,
)

class SettingsStorageImpl(
    private val dependencies: Dependencies,
) {

    @Pipe(fromArguments = true)
    interface Dependencies {

        val dbAccessor: DBAccessor

        companion object
    }

    val api: SettingsStorage = SettingsStorage(
        createAll = { Settings.createAll(dependencies.dbAccessor) },
        create = { userId ->
            Settings.create(
                userId = userId,
                dbAccessor = dependencies.dbAccessor,
            )
        },
    )
}
