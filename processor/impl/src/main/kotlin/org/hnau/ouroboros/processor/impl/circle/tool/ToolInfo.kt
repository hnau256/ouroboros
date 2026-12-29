package org.hnau.ouroboros.processor.impl.circle.tool

import ai.koog.agents.core.tools.Tool
import ai.koog.agents.core.tools.ToolDescriptor
import ai.koog.agents.core.tools.ToolParameterDescriptor
import ai.koog.agents.core.tools.annotations.InternalAgentToolsApi
import ai.koog.agents.core.tools.annotations.LLMDescription
import ai.koog.agents.core.tools.schema.getToolDescriptor
import ai.koog.serialization.TypeToken
import ai.koog.serialization.typeToken
import kotlinx.serialization.serializer
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.processor.api.tool.ToolId

@OptIn(InternalAgentToolsApi::class)
internal fun <I, O> ToolInfo<I, O>.createTool(
    id: ToolId,
): Tool<I, O> {
    val descriptor = getToolDescriptor(
        argsType = inType,
        toolName = id.id,
        toolDescription = description,
    ).withArgumentDescriptions(
        descriptions = argumentDescriptions,
    )
    return object : Tool<I, O>(
        argsType = inType,
        resultType = outType,
        descriptor = descriptor,
    ) {

        override suspend fun execute(
            args: I,
        ): O = execute.invoke(
            args,
        )
    }
}

private fun ToolDescriptor.withArgumentDescriptions(
    descriptions: Map<String, String>,
): ToolDescriptor = copy(
    requiredParameters = requiredParameters.map { parameter ->
        parameter.withDescription(
            descriptions = descriptions,
        )
    },
    optionalParameters = optionalParameters.map { parameter ->
        parameter.withDescription(
            descriptions = descriptions,
        )
    },
)

private fun ToolParameterDescriptor.withDescription(
    descriptions: Map<String, String>,
): ToolParameterDescriptor = descriptions
    .get(key = name)
    .foldNullable(
        ifNull = { this },
        ifNotNull = { description ->
            copy(
                description = description,
            )
        },
    )

internal class ToolInfo<in I, out O>(
    val inType: TypeToken,
    val outType: TypeToken,
    val description: String,
    val argumentDescriptions: Map<String, String> = emptyMap(),
    val execute: suspend (I) -> O,
) {

    companion object {

        inline fun <reified I, reified O> create(
            description: String,
            noinline execute: suspend (I) -> O,
        ): ToolInfo<I, O> {
            val serializer = serializer<I>()
            val argumentDescriptions = serializer
                .descriptor
                .let { descriptor ->
                    (0 until descriptor.elementsCount)
                        .mapNotNull { index ->
                            val propertyDescription = descriptor
                                .getElementAnnotations(index)
                                .filterIsInstance<LLMDescription>()
                                .firstOrNull()
                            if (propertyDescription != null) {
                                return@mapNotNull null
                            }
                            descriptor
                                .getElementDescriptor(index)
                                .annotations
                                .filterIsInstance<LLMDescription>()
                                .firstOrNull()
                                ?.let { typeDescription ->
                                    descriptor.getElementName(index) to typeDescription.value
                                }
                        }
                        .toMap()
                }
            return ToolInfo(
                inType = typeToken<I>(),
                outType = typeToken<O>(),
                description = description,
                execute = execute,
                argumentDescriptions = argumentDescriptions,
            )
        }
    }
}