package org.hnau.ouroboros.ui.client.model.settings.llmconfig.type

import arrow.core.None
import arrow.core.left
import arrow.core.raise.either
import arrow.core.right
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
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
import org.hnau.ouroboros.dto.llm.LLMConnectionConfig

class DeepseekConfigModel(
    scope: CoroutineScope,
    skeleton: Skeleton,
) {

    @Serializable
    data class Skeleton(
        val apiKey: InputSkeleton<String, ApiKey>,
        val model: InputSkeleton<String, String?>,
    ) {

        companion object {

            fun createForEdit(
                deepseek: LLMConnectionConfig.DeepSeek,
            ): Skeleton = Skeleton(
                apiKey = apiKeyFactory.createSkeleton(
                    value = deepseek.apiKey,
                    useValueAsInitial = true,
                ),
                model = modelFactory.createSkeleton(
                    value = deepseek.model,
                    useValueAsInitial = true,
                ),
            )

            fun createForNew(): Skeleton = Skeleton(
                apiKey = InputSkeleton(
                    initialValue = None,
                    state = "".toMutableStateFlowAsInitial(),
                ),
                model = InputSkeleton(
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

    val model: InputModel<String, String?, Nothing, InputType.Edit> = modelFactory.createModel(
        scope = scope,
        skeleton = skeleton.model,
    )

    val configOrNull: StateFlow<LLMConnectionConfig.DeepSeek?> =
        derivedStateFlowOf(scope) {
            either {
                LLMConnectionConfig.DeepSeek(
                    apiKey = apiKey.valueOrError.state.bind(),
                    model = model.valueOrError.state.bind(),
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

        private val modelFactory: InputModelFactory<String, String?, Nothing, InputType.Edit> =
            InputType.Edit.toInputModelFactory(
                parsingMapper = ParsingMapper(
                    encode = String?::orEmpty,
                    parse = { modelOrEmpty ->
                        modelOrEmpty
                            .trim()
                            .takeIf(String::isNotEmpty)
                            .right()
                    }
                )
            )
    }
}