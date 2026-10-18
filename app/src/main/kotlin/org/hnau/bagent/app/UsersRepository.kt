package org.hnau.bagent.app

import kotlinx.coroutines.flow.StateFlow
import org.hnau.bagent.processor.user.UserId
import org.hnau.commons.kotlin.KeyValue

interface UsersRepository {

    val users: StateFlow<List<KeyValue<UserId, UserRepository>>>
}