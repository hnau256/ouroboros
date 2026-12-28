package org.hnau.ouroboros.ui.client.projector.settings.llmconnection.main

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Key
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import org.hnau.commons.app.projector.fractal.SButton
import org.hnau.commons.app.projector.fractal.SIcon
import org.hnau.commons.app.projector.fractal.SItem
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.fractal.table.lazy.cells
import org.hnau.commons.app.projector.fractal.table.lazy.separator
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.instant
import org.hnau.commons.kotlin.fold
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.dto.llm.fold
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.main.LLMConnectionPresentModel
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.main.fold

class LLMConnectionPresentProjector(
    private val model: LLMConnectionPresentModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        val llmConnectionConfig: String = "Подключение к LLM",
        val llmProvider: String = "Провайдер",
        val deepSeek: String = "DeepSeek",
        val ollama: String = "Ollama",
        val models: String = "Модели",
        val modelsLoading: String = "Загрузка моделей…",
        val modelsLoadError: String = "Не удалось загрузить модели",
        val modelsEmpty: String = "Модели не найдены",
        val retry: String = "Повторить",
    )

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        val strings = dependencies.strings
        val modelsOrLoading = model
            .models
            .collectAsState()
            .value
        SScreen(
            contentPadding = contentPadding,
            title = { SText(strings.llmConnectionConfig) },
        ) {
            SLazyTable(
                orientation = Orientation.Vertical,
            ) {
                cell(key = "provider") {
                    val provider = model.provider
                    SPanel(
                        modifier = Modifier.fillMaxWidth(),
                        actionOrElseOrDisabled = ActionOrElse.instant(model.openProviderConfig),
                    ) {
                        SItem(
                            startAccessory = {
                                SIcon(
                                    Drawable.Vector(
                                        provider.fold(
                                            ifDeepSeek = { Icons.Default.Key },
                                            ifOllama = { Icons.Default.Cloud },
                                        )
                                    )
                                )
                            },
                            topAccessory = {
                                SText(strings.llmProvider)
                            },
                            endAccessory = {
                                SIcon(Drawable.Vector(Icons.Default.ChevronRight))
                            },
                        ) {
                            SText(
                                text = provider.fold(
                                    ifDeepSeek = { strings.deepSeek },
                                    ifOllama = { strings.ollama },
                                )
                            )
                        }
                    }
                }
                separator(key = "provider_models_separator")
                modelsOrLoading.fold(
                    ifLoading = {
                        cell(key = "models_loading") {
                            SPanel(
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                SItem(
                                    topAccessory = {
                                        SText(strings.models)
                                    },
                                ) {
                                    SText(strings.modelsLoading)
                                }
                            }
                        }
                    },
                    ifReady = { modelsOrError ->
                        modelsOrError.fold(
                            ifError = { error, retry ->
                                cell(key = "models_error") {
                                    SPanel(
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        SItem(
                                            topAccessory = {
                                                SText(strings.modelsLoadError)
                                            },
                                            bottomAccessory = error.foldNullable(
                                                ifNull = { null },
                                                ifNotNull = { errorMessage ->
                                                    {
                                                        SText(errorMessage)
                                                    }
                                                },
                                            ),
                                        ) {
                                            SButton(
                                                modifier = Modifier.fillMaxWidth(),
                                                actionOrElseOrDisabled = retry
                                                    .collectAsState()
                                                    .value,
                                                titleOrIcon = TitleOrIcon.Title(
                                                    strings.retry,
                                                ),
                                            )
                                        }
                                    }
                                }
                            },
                            ifSuccess = { models ->
                                if (models.isEmpty()) {
                                    cell(key = "models_empty") {
                                        SPanel(
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            SItem(
                                                topAccessory = {
                                                    SText(strings.models)
                                                },
                                            ) {
                                                SText(strings.modelsEmpty)
                                            }
                                        }
                                    }
                                } else {
                                    cells(
                                        items = models,
                                        key = { model -> model.id.id },
                                    ) { model ->
                                        val actionOrNull = model
                                            .selectIfNotSelected
                                            .collectAsState()
                                            .value
                                        val isSelected = actionOrNull == null
                                        SPanel(
                                            modifier = Modifier.fillMaxWidth(),
                                            actionOrElseOrDisabled = actionOrNull,
                                        ) {
                                            SItem(
                                                endAccessory = isSelected
                                                    .let { selected ->
                                                        if (selected) {
                                                            {
                                                                SIcon(
                                                                    Drawable.Vector(Icons.Default.Check)
                                                                )
                                                            }
                                                        } else {
                                                            null
                                                        }
                                                    },
                                            ) {
                                                SText(model.id.id)
                                            }
                                        }
                                    }
                                }
                            },
                        )
                    },
                )
            }
        }
    }
}
