package org.hnau.ouroboros.ui.client.projector.attentions

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import arrow.core.NonEmptyList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTableScope
import org.hnau.commons.app.projector.uikit.state.NullableStateContent
import org.hnau.commons.app.projector.uikit.transition.TransitionSpec
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.flow.state.ReusableStateScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapReusable
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.coroutines.instant
import org.hnau.ouroboros.ui.client.model.attentions.AttentionsModel
import org.hnau.ouroboros.ui.client.model.attentions.fold
import kotlin.time.Instant

class AttentionsProjector(
    scope: CoroutineScope,
    private val model: AttentionsModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings

        fun mainCircleIterationError(
            strings: MainCircleIterationErrorAttentionProjector.Strings,
        ): MainCircleIterationErrorAttentionProjector.Dependencies

        fun llmConnectionIsNotConfigured(
            strings: LLMConnectionIsNotConfiguredAttentionProjector.Strings,
        ): LLMConnectionIsNotConfiguredAttentionProjector.Dependencies
    }

    data class Strings(
        val attentions: String = "Требуется решение",
        val attentionsEmpty: String = "Нет объектов, требующих решения",
        val mainCircleIterationError: MainCircleIterationErrorAttentionProjector.Strings =
            MainCircleIterationErrorAttentionProjector.Strings(),
        val llmConnectionIsNotConfigured: LLMConnectionIsNotConfiguredAttentionProjector.Strings =
            LLMConnectionIsNotConfiguredAttentionProjector.Strings(),
    )

    @SealUp(
        variants = [
            Variant(type = MessageAttentionProjector::class),
            Variant(type = MainCircleIterationErrorAttentionProjector::class),
            Variant(type = LLMConnectionIsNotConfiguredAttentionProjector::class),
        ],
    )
    interface Element {

        fun content(scope: SLazyTableScope)

        companion object
    }

    private val attentions: StateFlow<StateFlow<NonEmptyList<AttentionsProjectorElement>>?> =
        model
            .attentions
            .mapWithScope(scope) { scope, attentionsStateFlowOrNull ->
                attentionsStateFlowOrNull?.mapReusable(scope) { nonEmptyAttentions ->
                    nonEmptyAttentions.map { attention ->
                        toProjectorElement(
                            timestamp = attention.timestamp,
                            attention = attention.value,
                        )
                    }
                }
            }

    private fun ReusableStateScope<Instant, AttentionsProjectorElement>.toProjectorElement(
        timestamp: Instant,
        attention: AttentionsModel.Attention,
    ): AttentionsProjectorElement = attention.fold(
        ifMessage = { message, markAsRead ->
            getOrPutItem(key = timestamp) {
                Element.messageAttentionProjector(
                    timestamp = timestamp,
                    message = message,
                    markAsRead = markAsRead,
                )
            }
        },
        ifMainCircleIterationError = { error, tryAgain ->
            getOrPutItem(key = timestamp) {
                Element.mainCircleIterationErrorAttentionProjector(
                    timestamp = timestamp,
                    error = error,
                    tryAgain = tryAgain,
                    dependencies = dependencies.mainCircleIterationError(
                        strings = dependencies.strings.mainCircleIterationError,
                    ),
                )
            }
        },
        ifLLMConnectionIsNotConfigured = { openLLMConfig ->
            getOrPutItem(key = timestamp) {
                Element.llmConnectionIsNotConfiguredAttentionProjector(
                    timestamp = timestamp,
                    openLLMConfig = openLLMConfig,
                    dependencies = dependencies.llmConnectionIsNotConfigured(
                        strings = dependencies.strings.llmConnectionIsNotConfigured,
                    ),
                )
            }
        },
    )

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        val strings = dependencies.strings
        SScreen(
            contentPadding = contentPadding,
            title = { SText(strings.attentions) },
            actions = {
                Action(
                    actionOrElseOrDisabled = ActionOrElse.instant { model.openStatus() },
                    titleOrIcon = TitleOrIcon.Icon(
                        Drawable.Vector(Icons.Default.Info),
                    ),
                )
                Action(
                    actionOrElseOrDisabled = ActionOrElse.instant { model.openSettings() },
                    titleOrIcon = TitleOrIcon.Icon(
                        Drawable.Vector(Icons.Default.Settings),
                    ),
                )
            },
        ) {
            attentions
                .collectAsState()
                .value
                .NullableStateContent(
                    transitionSpec = TransitionSpec.rememberCrossfade(),
                    nullContent = {
                        Box(
                            contentAlignment = Alignment.Center,
                        ) {
                            SPanel {
                                SText(strings.attentionsEmpty)
                            }
                        }
                    },
                ) { nonEmptyAttentionsStateFlow ->
                    val nonEmptyAttentions by nonEmptyAttentionsStateFlow.collectAsState()
                    SLazyTable(
                        orientation = Orientation.Vertical,
                    ) {
                        val tableScope = this
                        nonEmptyAttentions.forEach { attention ->
                            attention.content(tableScope)
                        }
                    }
                }
        }
    }
}
