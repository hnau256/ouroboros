package org.hnau.ouroboros.processor.api

import kotlinx.coroutines.flow.StateFlow
import org.hnau.ouroboros.dto.user.UserId

data class UsersProcessor(
    val users: StateFlow<Map<UserId, UserProcessor>>,
    val findUser: (UserId) -> UserProcessor?,
    val createUser: suspend () -> UserId,
) {

    data class Strings(
        val user: UserProcessor.Strings = UserProcessor.Strings(),
    )

    companion object
}
