package org.hnau.bagent.db.settings

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.some
import kotlinx.coroutines.flow.MutableStateFlow
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import java.util.concurrent.ConcurrentHashMap

class Settings private constructor(
    private val dbAccessor: DBAccessor,
    private val owner: String,
    private val values: ConcurrentHashMap<String, MutableStateFlow<Option<String>>>,
) {

    operator fun get(
        key: String,
    ): Setting<Option<String>, String> = values
        .computeIfAbsent(key) { None.toMutableStateFlowAsInitial() }
        .let { cache ->
            Setting(
                value = cache,
                update = { newValue ->
                    dbAccessor.withConnection { connection ->
                        connection.upsertSetting(
                            owner = owner,
                            key = key,
                            value = newValue,
                        )
                    }
                    cache.value = Some(newValue)
                },
            )
        }

    companion object {

        suspend fun create(
            dbAccessor: DBAccessor,
            owner: String,
        ): Settings = Settings(
            dbAccessor = dbAccessor,
            owner = owner,
            values = ConcurrentHashMap<String, MutableStateFlow<Option<String>>>().apply {
                dbAccessor
                    .withConnection { connection -> connection.readSettings(owner) }
                    .forEach { (key, value) ->
                        this[key] = value.some().toMutableStateFlowAsInitial()
                    }
            },
        )
    }
}
