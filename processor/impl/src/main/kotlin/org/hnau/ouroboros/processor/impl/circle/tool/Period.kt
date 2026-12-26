package org.hnau.ouroboros.processor.impl.circle.tool

import arrow.core.nonEmptyListOf
import arrow.core.toNonEmptyListOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import org.hnau.commons.gen.enumvalues.annotations.EnumValues
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.ifNull
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.serialization.MappingKSerializer
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@JvmInline
@Serializable(Period.Serializer::class)
internal value class Period(
    val duration: Duration,
) {

    data object Serializer : MappingKSerializer<String, Period>(
        base = String.serializer(),
        mapper = stringMapper,
    )

    @Fold
    @EnumValues
    internal enum class Part(
        val key: Char,
        val extractFromDuration: (Duration) -> Long,
        val toDuration: (count: Int) -> Duration,
    ) {
        Days(
            key = 'd',
            extractFromDuration = Duration::inWholeDays,
            toDuration = { count -> count.days },
        ),
        Hours(
            key = 'h',
            extractFromDuration = Duration::inWholeHours,
            toDuration = { count -> count.hours },
        ),
        Minutes(
            key = 'm',
            extractFromDuration = Duration::inWholeMinutes,
            toDuration = { count -> count.minutes },
        ),
        Seconds(
            key = 's',
            extractFromDuration = Duration::inWholeSeconds,
            toDuration = { count -> count.seconds },
        ),
    }

    companion object {

        private val localOnlyErrorStringMapper: Mapper<String, Period> = Mapper(
            direct = { encoded ->
                encoded
                    .filterNot(Char::isWhitespace)
                    .fold(
                        initial = Duration.ZERO to 0
                    ) { (val acc = first, val buffer = second), char ->

                        char
                            .digitToIntOrNull()
                            ?.let { digit ->
                                return@fold acc to (buffer * 10 + digit)
                            }

                        Part
                            .entries
                            .firstOrNull { period ->
                                period
                                    .key
                                    .equals(
                                        other = char,
                                        ignoreCase = true,
                                    )
                            }
                            ?.let { type ->
                                (acc + type.toDuration(buffer)) to 0
                            }

                        error("unexpected char '$char'")
                    }
                    .let { (val duration = first, val buffer = second) ->
                        if (buffer != 0) {
                            error("amount '$buffer' without dimension")
                        }
                        duration
                    }
                    .let(::Period)
            },
            reverse = { period ->
                Part
                    .entries
                    .mapNotNull { part ->
                        val amount = part
                            .extractFromDuration(period.duration)
                            .takeIf { it > 0 }
                            ?: return@mapNotNull null
                        KeyValue(
                            key = part,
                            value = amount,
                        )
                    }
                    .toNonEmptyListOrNull()
                    .ifNull {
                        nonEmptyListOf(
                            KeyValue(
                                key = Part.Seconds,
                                value = 0L,
                            )
                        )
                    }
                    .joinToString(
                        separator = "",
                    ) { (val part = key, val amount = value) ->
                        "${amount}${part.key}"
                    }
            }
        )

        val stringMapper: Mapper<String, Period> = Mapper(
            direct = { encoded ->
                try {
                    encoded.let(localOnlyErrorStringMapper.direct)
                } catch (error: IllegalStateException) {
                    error("Unable parse '${encoded}' to Period: ${error.message}")
                }
            },
            reverse = localOnlyErrorStringMapper.reverse,
        )
    }

}