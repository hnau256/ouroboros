package org.hnau.ouroboros.processor.api.storage

import arrow.core.NonEmptyList
import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.processor.api.async.AsyncLaunchInfo

data class AsyncsStorage(
    val read: suspend (userId: UserId) -> List<AsyncLaunchInfo>,
    val addToDB: suspend (userId: UserId, asyncLaunchInfos: NonEmptyList<AsyncLaunchInfo>) -> Unit,
    val removeFromDB: suspend (userId: UserId, asyncLaunchInfo: AsyncLaunchInfo) -> Unit,
) {

    companion object
}
