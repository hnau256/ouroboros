package org.hnau.ouroboros.dialog.api.tool

import kotlinx.serialization.KSerializer
import org.hnau.commons.gen.fold.annotations.Fold
import kotlinx.serialization.json.JsonElement
import org.hnau.commons.kotlin.coroutines.runCatchingCancellable
import org.hnau.ouroboros.dialog.api.DialogJson
import org.hnau.ouroboros.dialog.api.DialogToolId

data class DialogToolDescription(
    val id: DialogToolId,
    val description: String,
    val argumentsSchema: kotlinx.serialization.json.JsonObject,
)

data class StateToolResult<D, R>(
    val newState: D,
    val output: R,
)

data class DialogTool<D>(
    val description: DialogToolDescription,
    val execution: DialogToolExecution<D>,
)

@Fold
sealed interface DialogToolExecution<D>

data class StatelessToolExecution<D>(
    val execute: suspend (arguments: JsonElement) -> Result<String>,
) : DialogToolExecution<D>

data class StateBasedToolExecution<D>(
    val execute: suspend (
        state: D,
        arguments: JsonElement,
    ) -> Result<StateToolResult<D, String>>,
) : DialogToolExecution<D>

fun <D, A, R> statelessTool(
    id: DialogToolId,
    description: String,
    argumentsSerializer: KSerializer<A>,
    resultSerializer: KSerializer<R>,
    execute: suspend (arguments: A) -> Result<R>,
): DialogTool<D> = DialogTool(
    description = DialogToolDescription(
        id = id,
        description = description,
        argumentsSchema = argumentsSerializer.descriptor.toJsonSchema(),
    ),
    execution = StatelessToolExecution(
        execute = { arguments ->
            runCatchingCancellable {
                val decoded = DialogJson.decodeFromJsonElement(argumentsSerializer, arguments)
                execute(decoded).map { result ->
                    DialogJson.encodeToString(resultSerializer, result)
                }
            }.fold(
                onSuccess = { result -> result },
                onFailure = { error -> Result.failure(error) },
            )
        },
    ),
)

fun <D, A, R> stateBasedTool(
    id: DialogToolId,
    description: String,
    argumentsSerializer: KSerializer<A>,
    resultSerializer: KSerializer<R>,
    execute: suspend (
        state: D,
        arguments: A,
    ) -> Result<StateToolResult<D, R>>,
): DialogTool<D> = DialogTool(
    description = DialogToolDescription(
        id = id,
        description = description,
        argumentsSchema = argumentsSerializer.descriptor.toJsonSchema(),
    ),
    execution = StateBasedToolExecution(
        execute = { state, arguments ->
            runCatchingCancellable {
                val decoded = DialogJson.decodeFromJsonElement(argumentsSerializer, arguments)
                execute(state, decoded).map { result ->
                    StateToolResult(
                        newState = result.newState,
                        output = DialogJson.encodeToString(resultSerializer, result.output),
                    )
                }
            }.fold(
                onSuccess = { result -> result },
                onFailure = { error -> Result.failure(error) },
            )
        },
    ),
)
