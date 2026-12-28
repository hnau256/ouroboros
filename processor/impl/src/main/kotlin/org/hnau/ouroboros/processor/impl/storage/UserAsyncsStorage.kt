package org.hnau.ouroboros.processor.impl.storage

import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.processor.api.async.AsyncLaunchId
import org.hnau.ouroboros.processor.api.async.AsyncLaunchInfo
import org.hnau.ouroboros.processor.api.storage.AsyncsStorage

internal data class UserAsyncsStorage(
    val initialAsyncs: Map<AsyncLaunchId, AsyncLaunchInfo>,
    val addToDB: suspend (Map<AsyncLaunchId, AsyncLaunchInfo>) -> Unit,
    val removeFromDB: suspend (AsyncLaunchId) -> Unit,
)

internal suspend fun AsyncsStorage.bind(
    userId: UserId,
): UserAsyncsStorage = UserAsyncsStorage(
    initialAsyncs = read(userId),
    addToDB = { asyncLaunchInfos -> addToDB(userId, asyncLaunchInfos) },
    removeFromDB = { asyncLaunchId -> removeFromDB(userId, asyncLaunchId) },
)
