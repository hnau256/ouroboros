package org.hnau.bagent.ui.server.presenter

import kotlinx.coroutines.CoroutineScope
import org.hnau.bagent.db.UserStorage
import org.hnau.bagent.ui.common.LoggedState
import org.hnau.commons.gen.pipe.annotations.Pipe

class LoggedPresenter(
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
        tasks = TasksPresenter(
            scope = scope,
            tasksStorage = dependencies.userStorage.tasks,
        ).state,
    )
}
