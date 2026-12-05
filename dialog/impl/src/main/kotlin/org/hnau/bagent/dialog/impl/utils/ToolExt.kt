package org.hnau.bagent.dialog.impl.utils

import arrow.core.Either
import arrow.core.getOrElse
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.hnau.bagent.dialog.api.llm.ToolDescriptor
import org.hnau.bagent.dialog.api.tool.DialogTool
import org.hnau.bagent.dialog.api.tool.Tool
import org.hnau.bagent.dialog.api.tool.ToolId
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.commons.kotlin.KeyValue

internal fun Tool<*, *, *, *>.toDescriptor(
    id: ToolId,
): ToolDescriptor = ToolDescriptor(
    id = id,
    description = description,
    parameters = arguments.toJsonSchema(),
)

private fun Tool.Arguments<*>.toList(): List<Tool.Argument<*>> = when (this) {
    Tool.Arguments.Zero -> emptyList()
    is Tool.Arguments.One -> listOf(first)
    is Tool.Arguments.Two<*, *, *> -> listOf(first, second)
}

private fun Tool.Arguments<*>.toJsonSchema(): JsonObject {
    val arguments = toList()
    return buildJsonObject {
        put("type", "object")
        putJsonObject("properties") {
            arguments.forEach { argument ->
                put(
                    argument.name,
                    JsonObject(
                        argument.serializer.descriptor.toJsonSchema() +
                                ("description" to JsonPrimitive(argument.description)),
                    ),
                )
            }
        }
        putJsonArray("required") {
            arguments
                .filterNot { argument -> argument.serializer.descriptor.isNullable }
                .forEach { argument -> add(argument.name) }
        }
        put("additionalProperties", false)
    }
}

internal fun <I, S, E, O> Tool<I, S, E, O>.start(
    arguments: String,
): DBToolState = decodeArguments(arguments).fold(
    ifLeft = DBToolState::SystemError,
    ifRight = { inProgress(createInitialState()) },
)

internal fun jsonBlock(
    json: String,
): MarkDown = MarkDown("```json\n$json\n```")

internal fun <I, S, E, O> Tool<I, S, E, O>.describeArgumentsJson(
    arguments: String,
): MarkDown = decodeArguments(arguments).fold(
    ifLeft = { jsonBlock(arguments) },
    ifRight = describeArguments,
)

internal fun <I, S, E, O> Tool<I, S, E, O>.describeStateJson(
    state: DBToolState,
): MarkDown = when (state) {
    is DBToolState.InProgress -> describeJson(stateSerializer, state.state, describeState)
    is DBToolState.Success -> describeJson(resultSerializer, state.result, describeResult)
    is DBToolState.Error -> describeJson(errorSerializer, state.error, describeError)
    is DBToolState.SystemError -> MarkDown(state.message)
}

internal fun <I, S, E, O> Tool<I, S, E, O>.errorToLLMJson(
    error: JsonElement,
): String = Either
    .catch { errorToLLM(DialogJson.decodeFromJsonElement(errorSerializer, error)) }
    .getOrElse { error.toString() }

private fun <T> describeJson(
    serializer: KSerializer<T>,
    json: JsonElement,
    describe: (T) -> MarkDown,
): MarkDown = Either
    .catch { describe(DialogJson.decodeFromJsonElement(serializer, json)) }
    .getOrElse { jsonBlock(json.toString()) }

private fun <I, S, E, O> Tool<I, S, E, O>.inProgress(
    state: S,
): DBToolState.InProgress = DBToolState.InProgress(
    state = DialogJson.encodeToJsonElement(stateSerializer, state),
)

private fun <I, S, E, O> Tool<I, S, E, O>.decodeArguments(
    arguments: String,
): Either<String, I> = Either
    .catch { this.arguments.decode(parseArguments(arguments)) }
    .mapLeft { error -> "Invalid arguments: ${error.message}" }

private fun parseArguments(
    arguments: String,
): JsonObject = when (arguments.isBlank()) {
    true -> JsonObject(emptyMap())
    false -> DialogJson.parseToJsonElement(arguments).jsonObject
}

@Suppress("UNCHECKED_CAST")
private fun <I> Tool.Arguments<I>.decode(
    arguments: JsonObject,
): I = when (this) {
    Tool.Arguments.Zero -> Unit as I
    is Tool.Arguments.One -> first.decode(arguments)
    is Tool.Arguments.Two<*, *, I> -> decodeTwo(arguments)
}

private fun <A, B, R> Tool.Arguments.Two<A, B, R>.decodeTwo(
    arguments: JsonObject,
): R = build(
    first.decode(arguments),
    second.decode(arguments),
)

private fun <T> Tool.Argument<T>.decode(
    arguments: JsonObject,
): T = DialogJson.decodeFromJsonElement(
    serializer,
    arguments[name] ?: JsonNull,
)

internal suspend fun <I, S, E, O> Tool<I, S, E, O>.executeJson(
    arguments: String,
    initialState: JsonElement,
    onStateChanged: suspend (DBToolState.InProgress) -> Unit,
): DBToolState {
    val decodedArguments = decodeArguments(arguments).getOrElse { error ->
        return DBToolState.SystemError(error)
    }
    val state = Either
        .catch { DialogJson.decodeFromJsonElement(stateSerializer, initialState) }
        .getOrElse { error -> return DBToolState.SystemError("Invalid state: ${error.message}") }
        .let(::MutableStateFlow)
    val result = coroutineScope {
        val saving = launch {
            state
                .drop(1)
                .collect { newState -> onStateChanged(inProgress(newState)) }
        }
        execute(decodedArguments, state).also { saving.cancelAndJoin() }
    }
    return result.fold(
        ifLeft = { error ->
            DBToolState.Error(
                error = DialogJson.encodeToJsonElement(errorSerializer, error),
            )
        },
        ifRight = { output ->
            DBToolState.Success(
                result = DialogJson.encodeToJsonElement(resultSerializer, output),
            )
        },
    )
}

internal fun <D, I, S, E, O> DialogTool<D, I, S, E, O>.reduceDialogState(
    dialogState: D,
    result: JsonElement,
): D = updateDialogState
    ?.invoke(dialogState, DialogJson.decodeFromJsonElement(tool.resultSerializer, result))
    ?: dialogState

internal fun <S> List<KeyValue<ToolId, DialogTool<S, *, *, *, *>>>.toToolsMap(): Map<ToolId, DialogTool<S, *, *, *, *>> =
    associate { (toolId, tool) -> toolId to tool }

internal fun Map<ToolId, DialogTool<*, *, *, *, *>>.toTools(): Map<ToolId, Tool<*, *, *, *>> =
    mapValues { (_, dialogTool) -> dialogTool.tool }
