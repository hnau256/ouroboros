package org.hnau.bagent.ui.server.model

import kotlinx.coroutines.CoroutineScope
import org.hnau.bagent.db.UserStorage
import org.hnau.bagent.ui.common.LoggedState
import org.hnau.commons.gen.pipe.annotations.Pipe

class LoggedModel(
    scope: CoroutineScope,
    dependencies: Dependencies,
    logout: suspend () -> Unit,
) {

    @Pipe
    interface Dependencies {

        val userStorage: UserStorage
    }

    val state: LoggedState = LoggedState(
        logout = { logout() },
        tasks = TasksModel(
            scope = scope,
            tasksStorage = dependencies.userStorage.tasks,
        ).state,
    )
}
