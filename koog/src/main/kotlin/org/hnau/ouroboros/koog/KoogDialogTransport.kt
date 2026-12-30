package org.hnau.ouroboros.koog

import ai.koog.agents.core.tools.ToolDescriptor
import ai.koog.agents.core.tools.ToolParameterDescriptor
import ai.koog.agents.core.tools.ToolParameterType
import ai.koog.prompt.Prompt
import ai.koog.prompt.message.RequestMetaInfo
import ai.koog.prompt.message.ResponseMetaInfo
import arrow.core.Either
import arrow.core.raise.either
import arrow.core.right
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
import org.hnau.ouroboros.dialog.api.transport.DialogError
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
): Either<DialogError, DialogMessage.Assistant> = either {
    val connection = llmConnectionConfig.provider.toConnection()
    val model = connection
        .getModel(llmConnectionConfig.modelId)
        .fold(
            onSuccess = { model -> model },
            onFailure = { error ->
                raise(
                    DialogError(
                        message = error.message ?: "Model \"${llmConnectionConfig.modelId}\" is not found.",
                    )
                )
            },
        )
    val koogMessages = messages
        .toKoogMessages()
        .bind()
    val koogTools = tools.map { tool -> tool.toKoogToolDescriptor().bind() }
    val prompt = Prompt(
        messages = koogMessages,
        id = Uuid.random().toString(),
    )
    val response = connection
        .useClient { client ->
            runCatchingCancellable {
                client.execute(
                    prompt = prompt,
                    model = model,
                    tools = koogTools,
                )
            }
        }
        .fold(
            onSuccess = { assistant -> assistant },
            onFailure = { error ->
                raise(
                    DialogError(
                        message = error.message ?: error::class.simpleName ?: "LLM request failed.",
                    )
                )
            },
        )
    response.toDialogAssistant().bind()
}

private fun List<DialogMessage>.toKoogMessages(): Either<DialogError, List<KoogMessage>> = either {
    flatMap { message ->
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
                val assistantParts = parts.map { part -> part.toKoogResponsePart().bind() }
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
}

private fun AssistantPart.toKoogResponsePart(): Either<DialogError, KoogPart.ResponsePart> = foldRaw(
    ifText = { part -> KoogPart.Text(part.text).right() },
    ifReasoning = { part ->
        KoogPart.Reasoning(
            content = part.content,
            summary = part.summary,
            encrypted = part.encrypted,
            id = part.id,
        ).right()
    },
    ifToolCall = { part ->
        KoogPart.Tool.Call(
            id = part.callId.value,
            tool = part.toolId.value,
            args = DialogJson.encodeToString(JsonElement.serializer(), part.arguments),
        ).right()
    },
)

private fun KoogMessage.Assistant.toDialogAssistant(): Either<DialogError, DialogMessage.Assistant> = either {
    val parts = parts.map { part ->
        when (part) {
            is KoogPart.Text -> AssistantPart.Text(
                text = part.text,
            )

            is KoogPart.Reasoning -> AssistantPart.Reasoning(
                content = part.content,
                summary = part.summary,
                encrypted = part.encrypted,
                id = part.id,
            )

            is KoogPart.Attachment -> raise(
                DialogError("Attachments are not supported: ${part.source}")
            )

            is KoogPart.Tool.Call -> {
                val arguments = try {
                    DialogJson.parseToJsonElement(part.args)
                } catch (error: Exception) {
                    raise(DialogError("Invalid tool call arguments: ${error.message}"))
                }
                AssistantPart.ToolCall(
                    callId = ToolCallId(part.id ?: Uuid.random().toString()),
                    toolId = DialogToolId(part.tool),
                    arguments = arguments,
                )
            }

        }
    }
    DialogMessage.Assistant(parts = parts)
}

private fun DialogToolDescription.toKoogToolDescriptor(): Either<DialogError, ToolDescriptor> = either {
    val properties = argumentsSchema["properties"]?.jsonObject ?: JsonObject(emptyMap())
    val requiredNames = argumentsSchema["required"]
        ?.jsonArray
        ?.mapNotNull { element -> element.jsonPrimitive.contentOrNull }
        ?.toSet()
        ?: emptySet()
    val parameters = properties.map { (name, element) ->
        val propertySchema = element.jsonObject
        ToolParameterDescriptor(
            name = name,
            description = propertySchema["description"]?.jsonPrimitive?.contentOrNull ?: "",
            type = propertySchema.toKoogParameterType().bind(),
        )
    }
    ToolDescriptor(
        name = id.value,
        description = description,
        requiredParameters = parameters.filter { parameter -> parameter.name in requiredNames },
        optionalParameters = parameters.filter { parameter -> parameter.name !in requiredNames },
    )
}

private fun JsonObject.toKoogParameterType(): Either<DialogError, ToolParameterType> = either {
    val schema = this@toKoogParameterType
    stringValue("const")?.let { value ->
        return@either ToolParameterType.Enum(arrayOf(value))
    }
    val variants = listValue("oneOf") ?: listValue("anyOf")
    if (variants != null) {
        val variantTypes = variants.map { variant ->
            val variantSchema = variant.jsonObject
            ToolParameterDescriptor(
                name = "",
                description = variantSchema["description"]?.jsonPrimitive?.contentOrNull ?: "",
                type = variantSchema.toKoogParameterType().bind(),
            )
        }
        return@either ToolParameterType.AnyOf(variantTypes.toTypedArray())
    }
    when (stringValue("type")) {
        "boolean" -> ToolParameterType.Boolean
        "integer" -> ToolParameterType.Integer
        "number" -> ToolParameterType.Float
        "string" -> {
            val enumValues = listValue("enum")
            if (enumValues == null) {
                return@either ToolParameterType.String
            }
            ToolParameterType.Enum(
                enumValues
                    .mapNotNull { element -> element.jsonPrimitive.contentOrNull }
                    .toTypedArray()
            )
        }

        "null" -> ToolParameterType.Null
        "array" -> {
            val items = schema["items"]?.jsonObject
                ?: raise(DialogError("Array schema has no items."))
            ToolParameterType.List(
                itemsType = items.toKoogParameterType().bind(),
            )
        }

        "object" -> {
            val properties = schema["properties"]?.jsonObject ?: JsonObject(emptyMap())
            val requiredNames = schema["required"]
                ?.jsonArray
                ?.mapNotNull { element -> element.jsonPrimitive.contentOrNull }
                ?.toSet()
                ?: emptySet()
            val descriptors = properties.map { (name, element) ->
                val propertySchema = element.jsonObject
                ToolParameterDescriptor(
                    name = name,
                    description = propertySchema["description"]?.jsonPrimitive?.contentOrNull ?: "",
                    type = propertySchema.toKoogParameterType().bind(),
                )
            }
            val additional = schema["additionalProperties"]
            val additionalAllowed: Boolean?
            val additionalType: ToolParameterType?
            when (additional) {
                is JsonObject -> {
                    additionalAllowed = true
                    additionalType = additional.toKoogParameterType().bind()
                }

                is JsonPrimitive -> {
                    additionalAllowed = additional.booleanOrNull
                    additionalType = null
                }

                is JsonArray -> {
                    additionalAllowed = null
                    additionalType = null
                }

                null -> {
                    additionalAllowed = null
                    additionalType = null
                }
            }
            ToolParameterType.Object(
                properties = descriptors,
                requiredProperties = descriptors
                    .map(ToolParameterDescriptor::name)
                    .filter { name -> name in requiredNames },
                additionalProperties = additionalAllowed,
                additionalPropertiesType = additionalType,
            )
        }

        else -> raise(DialogError("Unsupported tool schema type."))
    }
}

private fun JsonObject.stringValue(
    key: String,
): String? = this[key]?.jsonPrimitive?.contentOrNull

private fun JsonObject.listValue(
    key: String,
): JsonArray? = this[key]?.jsonArray
