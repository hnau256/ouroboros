package org.hnau.ouroboros.processor.api.storage

import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.processor.api.async.AsyncLaunchId
import org.hnau.ouroboros.processor.api.async.AsyncLaunchInfo

data class AsyncsStorage(
    val read: suspend (userId: UserId) -> Map<AsyncLaunchId, AsyncLaunchInfo>,
    val addToDB: suspend (userId: UserId, asyncLaunchInfos: Map<AsyncLaunchId, AsyncLaunchInfo>) -> Unit,
    val removeFromDB: suspend (userId: UserId, asyncLaunchId: AsyncLaunchId) -> Unit,
) {

    companion object
}
