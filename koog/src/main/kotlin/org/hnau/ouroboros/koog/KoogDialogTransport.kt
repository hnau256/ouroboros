package org.hnau.ouroboros.koog

import ai.koog.agents.core.tools.ToolDescriptor
import ai.koog.agents.core.tools.ToolParameterDescriptor
import ai.koog.agents.core.tools.ToolParameterType
import ai.koog.prompt.Prompt
import ai.koog.prompt.message.RequestMetaInfo
import ai.koog.prompt.message.ResponseMetaInfo
import arrow.core.toNonEmptyListOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.hnau.commons.kotlin.coroutines.runCatchingCancellable
import org.hnau.ouroboros.dialog.api.DialogJson
import org.hnau.ouroboros.dialog.api.DialogToolId
import org.hnau.ouroboros.dialog.api.ToolCallId
import org.hnau.ouroboros.dialog.api.message.AssistantPart
import org.hnau.ouroboros.dialog.api.message.DialogMessage
import org.hnau.ouroboros.dialog.api.message.fold
import org.hnau.ouroboros.dialog.api.message.foldRaw
import org.hnau.ouroboros.dialog.api.tool.DialogToolDescription
import org.hnau.ouroboros.dialog.api.transport.DialogTransport
import org.hnau.ouroboros.dto.llm.LLMConnectionConfig
import kotlin.uuid.Uuid
import ai.koog.prompt.message.Message as KoogMessage
import ai.koog.prompt.message.MessagePart as KoogPart

fun DialogTransport.Companion.createKoog(
    llmConnectionConfig: LLMConnectionConfig,
): DialogTransport = DialogTransport(
    request = { messages, tools ->
        requestKoog(
            llmConnectionConfig = llmConnectionConfig,
            messages = messages,
            tools = tools,
        )
    },
)

private suspend fun requestKoog(
    llmConnectionConfig: LLMConnectionConfig,
    messages: List<DialogMessage>,
    tools: List<DialogToolDescription>,
): Result<DialogMessage.Assistant> {
    val connection = llmConnectionConfig.provider.toConnection()
    val model = connection
        .getModel(llmConnectionConfig.modelId)
        .getOrElse { error -> return Result.failure(error) }
    val koogMessages = messages.toKoogMessages()
    val koogTools = tools
        .fold(
            initial = Result.success(emptyList<ToolDescriptor>()),
        ) { current, tool ->
            current.flatMap { descriptors ->
                tool.toKoogToolDescriptor().map { descriptor ->
                    descriptors + descriptor
                }
            }
        }
        .getOrElse { error -> return Result.failure(error) }
    val prompt = Prompt(
        messages = koogMessages,
        id = Uuid.random().toString(),
    )
    val response = runCatchingCancellable {
        connection.useClient { client ->
            client.execute(
                prompt = prompt,
                model = model,
                tools = koogTools,
            )
        }
    }
        .getOrElse { error -> return Result.failure(error) }
    return response.toDialogAssistant()
}

private fun List<DialogMessage>.toKoogMessages(): List<KoogMessage> = flatMap { message ->
    message.fold(
        ifRequest = { role, content ->
            val koogMessage = role.fold(
                ifSystem = {
                    KoogMessage.System(
                        content = content,
                        metaInfo = RequestMetaInfo.Empty,
                    )
                },
                ifUser = {
                    KoogMessage.User(
                        content = content,
                        metaInfo = RequestMetaInfo.Empty,
                    )
                },
            )
            listOf(koogMessage)
        },
        ifAssistant = { parts ->
            val assistantParts = parts.map { part -> part.toKoogResponsePart() }
            val toolResults: List<KoogPart.RequestPart> = parts.mapNotNull { part ->
                part.foldRaw(
                    ifText = { null },
                    ifReasoning = { null },
                    ifToolCall = { call ->
                        call.result?.let { result ->
                            KoogPart.Tool.Result(
                                id = call.callId.value,
                                tool = call.toolId.value,
                                output = result.content,
                                isError = result.isError,
                            )
                        }
                    },
                )
            }
            val assistant = assistantParts
                .toNonEmptyListOrNull()
                ?.let { nonEmptyParts ->
                    KoogMessage.Assistant(
                        parts = nonEmptyParts,
                        metaInfo = ResponseMetaInfo.Empty,
                    )
                }
            val userWithToolResults = toolResults
                .toNonEmptyListOrNull()
                ?.let { nonEmptyToolResults ->
                    KoogMessage.User(
                        parts = nonEmptyToolResults,
                        metaInfo = RequestMetaInfo.Empty,
                    )
                }
            listOfNotNull(assistant, userWithToolResults)
        },
    )
}

private fun AssistantPart.toKoogResponsePart(): KoogPart.ResponsePart = foldRaw(
    ifText = { part -> KoogPart.Text(part.text) },
    ifReasoning = { part ->
        KoogPart.Reasoning(
            content = part.content,
            summary = part.summary,
            encrypted = part.encrypted,
            id = part.id,
        )
    },
    ifToolCall = { part ->
        KoogPart.Tool.Call(
            id = part.callId.value,
            tool = part.toolId.value,
            args = DialogJson.encodeToString(JsonElement.serializer(), part.arguments),
        )
    },
)

private fun KoogMessage.Assistant.toDialogAssistant(): Result<DialogMessage.Assistant> = parts
    .fold(
        initial = Result.success(emptyList<AssistantPart>()),
    ) { current, part ->
        current.flatMap { convertedParts ->
            part.toDialogAssistantPart().map { assistantPart ->
                convertedParts + assistantPart
            }
        }
    }
    .map { convertedParts ->
        DialogMessage.Assistant(parts = convertedParts)
    }

private fun KoogPart.toDialogAssistantPart(): Result<AssistantPart> = when (this) {
    is KoogPart.Text -> Result.success(
        AssistantPart.Text(
            text = text,
        )
    )

    is KoogPart.Reasoning -> Result.success(
        AssistantPart.Reasoning(
            content = content,
            summary = summary,
            encrypted = encrypted,
            id = id,
        )
    )

    is KoogPart.Attachment -> Result.failure(
        IllegalArgumentException("Attachments are not supported: $source")
    )

    is KoogPart.Tool.Call -> runCatchingCancellable {
        DialogJson.parseToJsonElement(args)
    }.fold(
        onSuccess = { arguments ->
            Result.success(
                AssistantPart.ToolCall(
                    callId = ToolCallId(id ?: Uuid.random().toString()),
                    toolId = DialogToolId(tool),
                    arguments = arguments,
                )
            )
        },
        onFailure = { error ->
            Result.failure(
                IllegalArgumentException("Invalid tool call arguments: ${error.message}", error)
            )
        },
    )

    is KoogPart.Tool.Result -> Result.failure(
        IllegalArgumentException("Tool result is not supported in assistant response.")
    )
}

private fun DialogToolDescription.toKoogToolDescriptor(): Result<ToolDescriptor> {
    val argumentsSchema = argumentsSerializer.descriptor.toJsonSchema()
    val properties = argumentsSchema["properties"]?.jsonObject ?: JsonObject(emptyMap())
    val requiredNames = argumentsSchema["required"]
        ?.jsonArray
        ?.mapNotNull { element -> element.jsonPrimitive.contentOrNull }
        ?.toSet()
        ?: emptySet()
    return properties.entries
        .fold(
            initial = Result.success(emptyList<ToolParameterDescriptor>()),
        ) { current, entry ->
            current.flatMap { parameters ->
                val name = entry.key
                val propertySchema = entry.value.jsonObject
                propertySchema.toKoogParameterType().map { type ->
                    parameters + ToolParameterDescriptor(
                        name = name,
                        description = propertySchema["description"]?.jsonPrimitive?.contentOrNull ?: "",
                        type = type,
                    )
                }
            }
        }
        .map { parameters ->
            ToolDescriptor(
                name = id.value,
                description = description,
                requiredParameters = parameters.filter { parameter -> parameter.name in requiredNames },
                optionalParameters = parameters.filter { parameter -> parameter.name !in requiredNames },
            )
        }
}

private data class KoogAdditionalProperties(
    val allowed: Boolean?,
    val type: ToolParameterType?,
)

private fun JsonObject.toKoogParameterType(): Result<ToolParameterType> {
    val schema = this
    val constValue = stringValue("const")
    if (constValue != null) {
        return Result.success(ToolParameterType.Enum(arrayOf(constValue)))
    }
    val variants = listValue("oneOf") ?: listValue("anyOf")
    if (variants != null) {
        return variants
            .fold(
                initial = Result.success(emptyList<ToolParameterDescriptor>()),
            ) { current, variant ->
                current.flatMap { descriptors ->
                    val variantSchema = variant.jsonObject
                    variantSchema.toKoogParameterType().map { type ->
                        descriptors + ToolParameterDescriptor(
                            name = "",
                            description = variantSchema["description"]?.jsonPrimitive?.contentOrNull ?: "",
                            type = type,
                        )
                    }
                }
            }
            .map { descriptors ->
                ToolParameterType.AnyOf(descriptors.toTypedArray())
            }
    }
    return when (stringValue("type")) {
        "boolean" -> Result.success(ToolParameterType.Boolean)
        "integer" -> Result.success(ToolParameterType.Integer)
        "number" -> Result.success(ToolParameterType.Float)
        "string" -> {
            val enumValues = listValue("enum")
            if (enumValues == null) {
                return Result.success(ToolParameterType.String)
            }
            Result.success(
                ToolParameterType.Enum(
                    enumValues
                        .mapNotNull { element -> element.jsonPrimitive.contentOrNull }
                        .toTypedArray()
                )
            )
        }

        "null" -> Result.success(ToolParameterType.Null)
        "array" -> schema["items"]?.jsonObject
            ?.toKoogParameterType()
            ?.map { itemsType ->
                ToolParameterType.List(
                    itemsType = itemsType,
                )
            }
            ?: Result.failure(IllegalArgumentException("Array schema has no items."))

        "object" -> {
            val properties = schema["properties"]?.jsonObject ?: JsonObject(emptyMap())
            val requiredNames = schema["required"]
                ?.jsonArray
                ?.mapNotNull { element -> element.jsonPrimitive.contentOrNull }
                ?.toSet()
                ?: emptySet()
            properties.entries
                .fold(
                    initial = Result.success(emptyList<ToolParameterDescriptor>()),
                ) { current, entry ->
                    current.flatMap { descriptors ->
                        val name = entry.key
                        val propertySchema = entry.value.jsonObject
                        propertySchema.toKoogParameterType().map { type ->
                            descriptors + ToolParameterDescriptor(
                                name = name,
                                description = propertySchema["description"]?.jsonPrimitive?.contentOrNull ?: "",
                                type = type,
                            )
                        }
                    }
                }
                .flatMap { descriptors ->
                    schema.toAdditionalPropertiesResult().map { additional ->
                        ToolParameterType.Object(
                            properties = descriptors,
                            requiredProperties = descriptors
                                .map(ToolParameterDescriptor::name)
                                .filter { name -> name in requiredNames },
                            additionalProperties = additional.allowed,
                            additionalPropertiesType = additional.type,
                        )
                    }
                }
        }

        else -> Result.failure(IllegalArgumentException("Unsupported tool schema type."))
    }
}

private fun JsonObject.toAdditionalPropertiesResult(): Result<KoogAdditionalProperties> {
    val additional = this["additionalProperties"]
    return when (additional) {
        is JsonObject -> additional.toKoogParameterType().map { type ->
            KoogAdditionalProperties(
                allowed = true,
                type = type,
            )
        }

        is JsonPrimitive -> Result.success(
            KoogAdditionalProperties(
                allowed = additional.booleanOrNull,
                type = null,
            )
        )

        is JsonArray -> Result.success(
            KoogAdditionalProperties(
                allowed = null,
                type = null,
            )
        )

        null -> Result.success(
            KoogAdditionalProperties(
                allowed = null,
                type = null,
            )
        )
    }
}

private inline fun <T, R> Result<T>.flatMap(
    transform: (T) -> Result<R>,
): Result<R> = fold(
    onSuccess = transform,
    onFailure = { error -> Result.failure(error) },
)

private fun JsonObject.stringValue(
    key: String,
): String? = this[key]?.jsonPrimitive?.contentOrNull

private fun JsonObject.listValue(
    key: String,
): JsonArray? = this[key]?.jsonArray
