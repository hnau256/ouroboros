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
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.hnau.bagent.dialog.api.llm.ToolDescriptor
import org.hnau.bagent.dialog.api.tool.LLMBinding
import org.hnau.bagent.dialog.api.tool.ToolDefinition
import org.hnau.bagent.dialog.api.tool.ToolId
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.foldNullable

internal fun ToolDefinition<*, *, *, *, *>.toDescriptor(
    id: ToolId,
): ToolDescriptor = ToolDescriptor(
    id = id,
    description = llm.description,
    parameters = llm.arguments.toJsonSchema(),
)

private fun LLMBinding.Arguments<*>.toList(): List<LLMBinding.Argument<*>> = when (this) {
    LLMBinding.Arguments.Zero -> emptyList()
    is LLMBinding.Arguments.One -> listOf(first)
    is LLMBinding.Arguments.Two<*, *, *> -> listOf(first, second)
}

private fun LLMBinding.Arguments<*>.toJsonSchema(): JsonObject {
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

internal fun <A, I, S, E, O> ToolDefinition<A, I, S, E, O>.start(
    arguments: String,
): DBToolState = llm.arguments.decode(arguments).fold(
    ifLeft = DBToolState::SystemError,
    ifRight = { inProgress(tool.createInitialState()) },
)

internal fun jsonBlock(
    json: String,
): MarkDown = MarkDown("```json\n$json\n```")

internal fun <A, I, S, E, O> ToolDefinition<A, I, S, E, O>.describeArgumentsJson(
    arguments: String,
): MarkDown = llm.arguments.decode(arguments).fold(
    ifLeft = { jsonBlock(arguments) },
    ifRight = view.describeArguments,
)

internal fun <A, I, S, E, O> ToolDefinition<A, I, S, E, O>.describeStateJson(
    state: DBToolState,
): MarkDown = state.fold(
    ifInProgress = { json -> describeJson(serialization.state, json, view.describeState) },
    ifSuccess = { json -> describeJson(serialization.result, json, view.describeResult) },
    ifError = { json -> describeJson(serialization.error, json, view.describeError) },
    ifSystemError = ::MarkDown,
)

internal fun <A, I, S, E, O> ToolDefinition<A, I, S, E, O>.resultToLLMJson(
    result: JsonElement,
): String = convertJson(serialization.result, result, llm.resultToLLM)

internal fun <A, I, S, E, O> ToolDefinition<A, I, S, E, O>.errorToLLMJson(
    error: JsonElement,
): String = convertJson(serialization.error, error, llm.errorToLLM)

private fun <T> convertJson(
    serializer: KSerializer<T>,
    json: JsonElement,
    convert: (T) -> String,
): String = Either
    .catch { convert(DialogJson.decodeFromJsonElement(serializer, json)) }
    .getOrElse { json.toString() }

private fun <T> describeJson(
    serializer: KSerializer<T>,
    json: JsonElement,
    describe: (T) -> MarkDown,
): MarkDown = Either
    .catch { describe(DialogJson.decodeFromJsonElement(serializer, json)) }
    .getOrElse { jsonBlock(json.toString()) }

private fun <A, I, S, E, O> ToolDefinition<A, I, S, E, O>.inProgress(
    state: S,
): DBToolState.InProgress = DBToolState.InProgress(
    state = DialogJson.encodeToJsonElement(serialization.state, state),
)

private fun <A> LLMBinding.Arguments<A>.decode(
    arguments: String,
): Either<String, A> = Either
    .catch { decode(parseArguments(arguments)) }
    .mapLeft { error -> "Invalid arguments: ${error.message}" }

private fun parseArguments(
    arguments: String,
): JsonObject = arguments.isBlank().foldBoolean(
    ifTrue = { JsonObject(emptyMap()) },
    ifFalse = { DialogJson.parseToJsonElement(arguments).jsonObject },
)

@Suppress("UNCHECKED_CAST")
private fun <A> LLMBinding.Arguments<A>.decode(
    arguments: JsonObject,
): A = when (this) {
    LLMBinding.Arguments.Zero -> Unit as A
    is LLMBinding.Arguments.One -> first.decode(arguments)
    is LLMBinding.Arguments.Two<*, *, A> -> decodeTwo(arguments)
}

private fun <A, B, R> LLMBinding.Arguments.Two<A, B, R>.decodeTwo(
    arguments: JsonObject,
): R = build(
    first.decode(arguments),
    second.decode(arguments),
)

private fun <T> LLMBinding.Argument<T>.decode(
    arguments: JsonObject,
): T = DialogJson.decodeFromJsonElement(
    serializer,
    arguments[name].foldNullable(
        ifNull = { JsonNull },
        ifNotNull = { argument -> argument },
    ),
)

internal suspend fun <A, I, S, E, O> ToolDefinition<A, I, S, E, O>.execute(
    arguments: String,
    initialState: JsonElement,
    onStateChanged: suspend (DBToolState.InProgress) -> Unit,
): DBToolState {
    val decodedArguments = llm.arguments.decode(arguments).getOrElse { error ->
        return DBToolState.SystemError(error)
    }
    val state = Either
        .catch { DialogJson.decodeFromJsonElement(serialization.state, initialState) }
        .getOrElse { error -> return DBToolState.SystemError("Invalid state: ${error.message}") }
        .let(::MutableStateFlow)
    val input = buildInput(decodedArguments)
    val result = coroutineScope {
        val saving = launch {
            state
                .drop(1)
                .collect { newState -> onStateChanged(inProgress(newState)) }
        }
        tool.execute(input, state).also { saving.cancelAndJoin() }
    }
    return result.fold(
        ifLeft = { error ->
            DBToolState.Error(
                error = DialogJson.encodeToJsonElement(serialization.error, error),
            )
        },
        ifRight = { output ->
            DBToolState.Success(
                result = DialogJson.encodeToJsonElement(serialization.result, output),
            )
        },
    )
}

internal fun List<KeyValue<ToolId, ToolDefinition<*, *, *, *, *>>>.toToolsMap(): Map<ToolId, ToolDefinition<*, *, *, *, *>> =
    associate { (toolId, tool) -> toolId to tool }
