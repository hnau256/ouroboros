package org.hnau.ouroboros.processor.api.storage

import org.hnau.ouroboros.dto.user.UserId

data class UsersStorage(
    val insert: suspend (userId: UserId) -> Unit,
) {

    companion object
}
