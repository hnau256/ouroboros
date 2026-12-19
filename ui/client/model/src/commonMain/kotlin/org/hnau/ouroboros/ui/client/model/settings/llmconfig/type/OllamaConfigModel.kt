package org.hnau.ouroboros.ui.client.model.settings.llmconfig.type

import arrow.core.Either
import arrow.core.None
import arrow.core.raise.either
import arrow.core.right
import arrow.core.toOption
import io.ktor.http.Url
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.ouroboros.dto.llm.LLMConnectionConfig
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
import org.hnau.commons.kotlin.it

class OllamaConfigModel(
    scope: CoroutineScope,
    skeleton: Skeleton,
) {

    @Serializable
    data class Skeleton(
        val url: InputSkeleton<String, String?>,
        val model: InputSkeleton<String, String>,
    ) {

        companion object {

            fun createForEdit(
                ollama: LLMConnectionConfig.Ollama,
            ): Skeleton = Skeleton(
                url = urlFactory.createSkeleton(
                    value = ollama.url,
                    useValueAsInitial = true,
                ),
                model = modelFactory.createSkeleton(
                    value = ollama.model,
                    useValueAsInitial = true,
                ),
            )

            fun createForNew(): Skeleton = Skeleton(
                url = InputSkeleton(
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

    val url: InputModel<String, String?, Unit, InputType.Edit> = urlFactory.createModel(
        scope = scope,
        skeleton = skeleton.url,
    )

    val model: InputModel<String, String, Unit, InputType.Edit> = modelFactory.createModel(
        scope = scope,
        skeleton = skeleton.model,
    )

    val configOrNull: StateFlow<LLMConnectionConfig.Ollama?> =
        derivedStateFlowOf(scope) {
            either {
                LLMConnectionConfig.Ollama(
                    url = url.valueOrError.state.bind(),
                    model = model.valueOrError.state.bind(),
                )
            }.getOrNull()
        }

    companion object {

        private val urlFactory: InputModelFactory<String, String?, Unit, InputType.Edit> =
            InputType.Edit.toInputModelFactory(
                parsingMapper = ParsingMapper(
                    encode = { it.orEmpty() },
                    parse = { encodedUrl ->
                        val trimmed = encodedUrl.trim()
                        if (trimmed.isEmpty()) {
                            return@ParsingMapper null.right()
                        }
                        Either
                            .catch { Url(trimmed); trimmed }
                            .mapLeft { }
                    }
                )
            )

        private val modelFactory: InputModelFactory<String, String, Unit, InputType.Edit> =
            InputType.Edit.toInputModelFactory(
                parsingMapper = ParsingMapper(
                    encode = ::it,
                    parse = { model ->
                        model.trim()
                            .takeIf(String::isNotEmpty)
                            .toOption()
                            .toEither { }
                    }
                )
            )
    }
}