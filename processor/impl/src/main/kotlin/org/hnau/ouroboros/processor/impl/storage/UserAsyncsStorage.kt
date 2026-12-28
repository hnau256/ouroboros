package org.hnau.ouroboros.processor.impl.storage

import arrow.core.NonEmptyList
import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.processor.api.async.AsyncLaunchInfo
import org.hnau.ouroboros.processor.api.storage.AsyncsStorage

internal data class UserAsyncsStorage(
    val initialAsyncs: List<AsyncLaunchInfo>,
    val addToDB: suspend (NonEmptyList<AsyncLaunchInfo>) -> Unit,
    val removeFromDB: suspend (AsyncLaunchInfo) -> Unit,
)

internal suspend fun AsyncsStorage.bind(
    userId: UserId,
): UserAsyncsStorage = UserAsyncsStorage(
    initialAsyncs = read(userId),
    addToDB = { asyncLaunchInfos -> addToDB(userId, asyncLaunchInfos) },
    removeFromDB = { asyncLaunchInfo -> removeFromDB(userId, asyncLaunchInfo) },
)
