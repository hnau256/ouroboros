package org.hnau.bagent.db.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dto.user.UserId
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial

internal class ColumnSetting<T>(
    private val dbAccessor: DBAccessor,
    private val userId: UserId,
    private val column: UserSettingsColumn,
    private val codec: SettingCodec<T>,
    initialRaw: String?,
) : Setting<T> {

    private val state: MutableStateFlow<T> = codec
        .decode(initialRaw)
        .toMutableStateFlowAsInitial()

    private val mutex: Mutex = Mutex()

    override val value: StateFlow<T>
        get() = state

    override suspend fun <R> update(
        block: suspend (T) -> Pair<T, R>,
    ): R = mutex.withLock {
        (val newValue = first, val result = second) = block(state.value)
        dbAccessor.withConnection { connection ->
            connection.updateUserSetting(
                userId = userId,
                column = column,
                value = codec.encode(newValue),
            )
        }
        state.value = newValue
        result
    }
}
