package org.hnau.bagent.db.settings

import arrow.core.Option
import arrow.core.getOrElse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.mapper.Mapper

fun <T> Setting<Option<T>, T>.withDefault(
    scope: CoroutineScope,
    getDefault: () -> T,
): Setting<T, T> = object : Setting<T, T> {

    private val source: Setting<Option<T>, T>
        get() = this@withDefault

    override val value: StateFlow<T> = source
        .value
        .mapState(scope) { option ->
            option.getOrElse(getDefault)
        }

    override suspend fun <R> access(
        block: suspend (T) -> Pair<T, R>,
    ): R = source.access { option ->
        block(
            option.getOrElse(getDefault)
        )
    }
}

@JvmName("mapOptionSetting")
fun <I, O> Setting<Option<I>, I>.map(
    scope: CoroutineScope,
    mapper: Mapper<I, O>,
): Setting<Option<O>, O> = object : Setting<Option<O>, O> {

    private val source: Setting<Option<I>, I>
        get() = this@map

    override val value: StateFlow<Option<O>> = source
        .value
        .mapState(scope) { option ->
            option.map(mapper.direct)
        }

    override suspend fun <R> access(
        block: suspend (Option<O>) -> Pair<O, R>,
    ): R = source.access { option ->
        val transformedOption = option.map(mapper.direct)
        (val newValue = first, val result = second) = block(transformedOption)
        val transformedNewValue = mapper.reverse(newValue)
        transformedNewValue to result
    }
}

@JvmName("mapSetting")
fun <I, O> Setting<I, I>.map(
    scope: CoroutineScope,
    mapper: Mapper<I, O>,
): Setting<O, O> = object : Setting<O, O> {

    private val source: Setting<I, I>
        get() = this@map

    override val value: StateFlow<O> = source
        .value
        .mapState(scope) { current ->
            mapper.direct(current)
        }

    override suspend fun <R> access(
        block: suspend (O) -> Pair<O, R>,
    ): R = source.access { option ->
        val transformedOption = option.let(mapper.direct)
        (val newValue = first, val result = second) = block(transformedOption)
        val transformedNewValue = mapper.reverse(newValue)
        transformedNewValue to result
    }
}
