package org.hnau.bagent.dialog.impl.utils

import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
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

internal fun Tool<*, *, *>.toDescriptor(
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

internal fun <I, S, O> Tool<I, S, O>.createInitialStateJson(
    arguments: String,
): JsonElement {
    this.arguments.decode(parseArguments(arguments))
    return DialogJson.encodeToJsonElement(stateSerializer, createInitialState())
}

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

internal suspend fun <I, S, O> Tool<I, S, O>.executeJson(
    arguments: String,
    initialState: JsonElement,
    onStateChanged: suspend (JsonElement) -> Unit,
): JsonElement {
    val decodedArguments = this.arguments.decode(parseArguments(arguments))
    val state = MutableStateFlow(DialogJson.decodeFromJsonElement(stateSerializer, initialState))
    return coroutineScope {
        val saving = launch {
            state
                .drop(1)
                .collect { newState ->
                    onStateChanged(DialogJson.encodeToJsonElement(stateSerializer, newState))
                }
        }
        val result = execute(decodedArguments, state)
        saving.cancelAndJoin()
        DialogJson.encodeToJsonElement(resultSerializer, result)
    }
}

internal fun <D, I, S, O> DialogTool<D, I, S, O>.reduceDialogState(
    dialogState: D,
    result: JsonElement,
): D = updateDialogState
    ?.invoke(dialogState, DialogJson.decodeFromJsonElement(tool.resultSerializer, result))
    ?: dialogState
