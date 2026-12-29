package org.hnau.ouroboros.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import org.hnau.commons.app.projector.stack.Content
import org.hnau.commons.app.projector.stack.StackProjectorTail
import org.hnau.commons.app.projector.uikit.bubble.Bubble
import org.hnau.commons.app.projector.uikit.bubble.BubblesShower
import org.hnau.commons.app.projector.uikit.bubble.showBubbles
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.ouroboros.ui.client.model.LoggedModel
import org.hnau.ouroboros.ui.client.model.LoggedModelElement
import org.hnau.ouroboros.ui.client.model.fold
import org.hnau.ouroboros.ui.client.projector.asyncs.AsyncsProjector
import org.hnau.ouroboros.ui.client.projector.attentions.AttentionsProjector
import org.hnau.ouroboros.ui.client.projector.events.EventsProjector
import org.hnau.ouroboros.ui.client.projector.settings.SettingsProjector
import org.hnau.ouroboros.ui.client.projector.status.StatusProjector

class LoggedProjector(
    private val scope: CoroutineScope,
    private val model: LoggedModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings

        val bubblesShower: BubblesShower

        fun attentions(
            strings: AttentionsProjector.Strings,
        ): AttentionsProjector.Dependencies

        fun status(
            strings: StatusProjector.Strings,
        ): StatusProjector.Dependencies

        fun messages(
            strings: MessagesProjector.Strings,
        ): MessagesProjector.Dependencies

        fun memory(
            strings: MemoryProjector.Strings,
        ): MemoryProjector.Dependencies

        fun events(
            strings: EventsProjector.Strings,
        ): EventsProjector.Dependencies

        fun asyncs(
            strings: AsyncsProjector.Strings,
        ): AsyncsProjector.Dependencies

        fun settings(
            strings: SettingsProjector.Strings,
        ): SettingsProjector.Dependencies
    }

    data class Strings(
        val attentions: AttentionsProjector.Strings = AttentionsProjector.Strings(),
        val status: StatusProjector.Strings = StatusProjector.Strings(),
        val messages: MessagesProjector.Strings = MessagesProjector.Strings(),
        val memory: MemoryProjector.Strings = MemoryProjector.Strings(),
        val events: EventsProjector.Strings = EventsProjector.Strings(),
        val asyncs: AsyncsProjector.Strings = AsyncsProjector.Strings(),
        val settings: SettingsProjector.Strings = SettingsProjector.Strings(),
    )

    init {
        dependencies.bubblesShower.showBubbles(
            scope = scope,
            bubbles = model
                .newMessages
                .messages
                .map { message -> Bubble(text = message.text) },
        )
    }

    @SealUp(
        variants = [
            Variant(type = AttentionsProjector::class),
            Variant(type = StatusProjector::class),
            Variant(type = MessagesProjector::class),
            Variant(type = MemoryProjector::class),
            Variant(type = EventsProjector::class),
            Variant(type = AsyncsProjector::class),
            Variant(type = SettingsProjector::class),
        ],
    )
    interface Element {

        @Composable
        fun Content(
            contentPadding: PaddingValues,
        )

        companion object
    }

    private val tail: StateFlow<StackProjectorTail<Int, LoggedProjectorElement>> =
        StackProjectorTail(
            scope = scope,
            modelsStack = model.stack,
            extractKey = LoggedModelElement::ordinal,
            createProjector = { scope, model ->
                model.fold(
                    ifAttentionsModel = { attentionsModel ->
                        Element.attentionsProjector(
                            scope = scope,
                            model = attentionsModel,
                            dependencies = dependencies.attentions(
                                strings = dependencies.strings.attentions,
                            ),
                        )
                    },
                    ifStatusModel = { statusModel ->
                        Element.statusProjector(
                            scope = scope,
                            model = statusModel,
                            dependencies = dependencies.status(
                                strings = dependencies.strings.status,
                            ),
                        )
                    },
                    ifSettingsModel = { settingsModel ->
                        Element.settingsProjector(
                            scope = scope,
                            model = settingsModel,
                            dependencies = dependencies.settings(
                                strings = dependencies.strings.settings,
                            ),
                        )
                    },
                    ifMessagesModel = { messagesModel ->
                        Element.messagesProjector(
                            scope = scope,
                            model = messagesModel,
                            dependencies = dependencies.messages(
                                strings = dependencies.strings.messages,
                            ),
                        )
                    },
                    ifMemoryModel = { memoryModel ->
                        Element.memoryProjector(
                            scope = scope,
                            model = memoryModel,
                            dependencies = dependencies.memory(
                                strings = dependencies.strings.memory,
                            ),
                        )
                    },
                    ifEventsModel = { eventsModel ->
                        Element.eventsProjector(
                            scope = scope,
                            model = eventsModel,
                            dependencies = dependencies.events(
                                strings = dependencies.strings.events,
                            ),
                        )
                    },
                    ifAsyncsModel = { asyncsModel ->
                        Element.asyncsProjector(
                            scope = scope,
                            model = asyncsModel,
                            dependencies = dependencies.asyncs(
                                strings = dependencies.strings.asyncs,
                            ),
                        )
                    },
                )
            }
        )

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        tail.Content { elementProjector ->
            elementProjector.Content(
                contentPadding = contentPadding,
            )
        }
    }
}
