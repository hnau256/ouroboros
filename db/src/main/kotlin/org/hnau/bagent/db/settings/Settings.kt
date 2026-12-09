package org.hnau.bagent.db.settings

import arrow.core.None
import arrow.core.Option
import arrow.core.some
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import java.util.concurrent.ConcurrentHashMap

class Settings private constructor(
    private val dbAccessor: DBAccessor,
    private val owner: String,
    private val values: ConcurrentHashMap<String, Entry>,
) {

    operator fun get(
        key: String,
    ): Setting<Option<String>, String> {

        val entry = values.computeIfAbsent(key) {
            None.let(::Entry)
        }

        return object : Setting<Option<String>, String> {

            override val value: StateFlow<Option<String>>
                get() = entry.value

            override suspend fun <R> access(
                block: suspend (Option<String>) -> Pair<String, R>,
            ): R = entry
                .mutex
                .withLock {
                    (val newValue = first, val result = second) = block(entry.value.value)
                    dbAccessor.withConnection { connection ->
                        connection.upsertSetting(
                            owner = owner,
                            key = key,
                            value = newValue,
                        )
                    }
                    entry.value.value = newValue.some()
                    result
                }
        }
    }

    private class Entry(
        initial: Option<String>,
    ) {

        val value: MutableStateFlow<Option<String>> =
            initial.toMutableStateFlowAsInitial()

        val mutex: Mutex = Mutex()
    }

    companion object {

        suspend fun create(
            dbAccessor: DBAccessor,
            owner: String,
        ): Settings = Settings(
            dbAccessor = dbAccessor,
            owner = owner,
            values = ConcurrentHashMap(
                dbAccessor.withConnection { connection ->
                    connection
                        .readSettings(owner)
                        .mapValues { (val value) ->
                            value
                                .some()
                                .let(::Entry)
                        }
                }
            ),
        )
    }
}
