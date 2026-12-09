package org.hnau.bagent.db.settings

import arrow.core.Option
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.mapper.Mapper
import kotlin.jvm.JvmName

data class Setting<S, T>(
    val value: StateFlow<S>,
    val update: suspend (T) -> Unit,
)

fun <T> Setting<Option<T>, T>.withDefault(
    scope: CoroutineScope,
    getDefault: () -> T,
): Setting<T, T> = Setting(
    value = value.mapState(scope) { option -> option.fold(ifEmpty = getDefault, ifSome = { it }) },
    update = update,
)

@JvmName("mapOptionSetting")
fun <I, O> Setting<Option<I>, I>.map(
    scope: CoroutineScope,
    mapper: Mapper<I, O>,
): Setting<Option<O>, O> = Setting(
    value = value.mapState(scope) { option -> option.map(mapper.direct) },
    update = { newValue -> update(mapper.reverse(newValue)) },
)

@JvmName("mapSetting")
fun <I, O> Setting<I, I>.map(
    scope: CoroutineScope,
    mapper: Mapper<I, O>,
): Setting<O, O> = Setting(
    value = value.mapState(scope) { current -> mapper.direct(current) },
    update = { newValue -> update(mapper.reverse(newValue)) },
)
