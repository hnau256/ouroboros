package org.hnau.bagent.dialog.api.tool

import arrow.core.Either
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
import org.hnau.bagent.dto.markdown.MarkDown

fun <I, E, O> Tool.Companion.stateless(
    execute: suspend (input: I) -> Either<E, O>,
): Tool<I, Unit, E, O> = Tool(
    createInitialState = {},
    execute = { input, _ -> execute(input) },
)

fun <E, O> ToolSerialization.Companion.stateless(
    error: KSerializer<E>,
    result: KSerializer<O>,
): ToolSerialization<Unit, E, O> = ToolSerialization(
    state = Unit.serializer(),
    error = error,
    result = result,
)

fun <A, E, O> ToolView.Companion.stateless(
    describeArguments: (A) -> MarkDown,
    describeInProgress: MarkDown,
    describeResult: (O) -> MarkDown,
    describeError: (E) -> MarkDown,
): ToolView<A, Unit, E, O> = ToolView(
    describeArguments = describeArguments,
    describeState = { describeInProgress },
    describeResult = describeResult,
    describeError = describeError,
)
