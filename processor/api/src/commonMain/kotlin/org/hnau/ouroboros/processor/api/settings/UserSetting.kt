package org.hnau.ouroboros.processor.api.settings

import kotlinx.coroutines.flow.StateFlow

data class UserSetting<T>(
    val value: StateFlow<T>,
    val update: suspend (T) -> Unit,
)
