package org.hnau.ouroboros.ui.client.model.settings.llmconfig.provider.type

import arrow.core.None
import arrow.core.left
import arrow.core.raise.either
import arrow.core.right
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.app.model.input.InputModel
import org.hnau.commons.app.model.input.InputSkeleton
import org.hnau.commons.app.model.input.InputType
import org.hnau.commons.app.model.input.factory.InputModelFactory
import org.hnau.commons.app.model.input.factory.createModel
import org.hnau.commons.app.model.input.factory.createSkeleton
import org.hnau.commons.app.model.input.factory.toInputModelFactory
import org.hnau.commons.app.model.input.parser.ParsingMapper
import org.hnau.commons.kotlin.coroutines.flow.state.derivedStateFlowOf
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.dto.llm.ApiKey
import org.hnau.ouroboros.dto.llm.LLMProviderConnectionConfig

class DeepseekConfigModel(
    scope: CoroutineScope,
    skeleton: Skeleton,
) {

    @Serializable
    data class Skeleton(
        val apiKey: InputSkeleton<String, ApiKey>,
    ) {

        companion object {

            fun createForEdit(
                deepseek: LLMProviderConnectionConfig.DeepSeek,
            ): Skeleton = Skeleton(
                apiKey = apiKeyFactory.createSkeleton(
                    value = deepseek.apiKey,
                    useValueAsInitial = true,
                ),
            )

            fun createForNew(): Skeleton = Skeleton(
                apiKey = InputSkeleton(
                    initialValue = None,
                    state = "".toMutableStateFlowAsInitial(),
                ),
            )
        }
    }

    val apiKey: InputModel<String, ApiKey, Unit, InputType.Edit> = apiKeyFactory.createModel(
        scope = scope,
        skeleton = skeleton.apiKey,
    )

    val configOrNull: StateFlow<LLMProviderConnectionConfig.DeepSeek?> =
        derivedStateFlowOf(scope) {
            either {
                LLMProviderConnectionConfig.DeepSeek(
                    apiKey = apiKey.valueOrError.state.bind(),
                )
            }.getOrNull()
        }

    companion object {

        private val apiKeyFactory: InputModelFactory<String, ApiKey, Unit, InputType.Edit> =
            InputType.Edit.toInputModelFactory(
                parsingMapper = ParsingMapper(
                    encode = ApiKey::value,
                    parse = { encodedApiKey ->
                        encodedApiKey
                            .trim()
                            .let(ApiKey::tryCreate)
                            .foldNullable(
                                ifNull = { Unit.left() },
                                ifNotNull = ApiKey::right,
                            )
                    }
                )
            )
    }

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}