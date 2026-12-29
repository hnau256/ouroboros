package org.hnau.ouroboros.ui.client.model

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.stack.NonEmptyStack
import org.hnau.commons.app.model.stack.SkeletonWithModel
import org.hnau.commons.app.model.stack.goBackHandler
import org.hnau.commons.app.model.stack.modelsOnly
import org.hnau.commons.app.model.stack.push
import org.hnau.commons.app.model.stack.withModels
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.ouroboros.ui.client.model.asyncs.AsyncsModel
import org.hnau.ouroboros.ui.client.model.asyncs.AsyncsOpener
import org.hnau.ouroboros.ui.client.model.attentions.AttentionsModel
import org.hnau.ouroboros.ui.client.model.events.EventsModel
import org.hnau.ouroboros.ui.client.model.events.EventsOpener
import org.hnau.ouroboros.ui.client.model.memory.MemoryModel
import org.hnau.ouroboros.ui.client.model.memory.MemoryOpener
import org.hnau.ouroboros.ui.client.model.messages.MessagesModel
import org.hnau.ouroboros.ui.client.model.messages.MessagesOpener
import org.hnau.ouroboros.ui.client.model.settings.SettingsModel
import org.hnau.ouroboros.ui.client.model.settings.SettingsOpener
import org.hnau.ouroboros.ui.client.model.status.StatusModel
import org.hnau.ouroboros.ui.client.model.status.StatusOpener
import org.hnau.ouroboros.ui.common.AsyncsState
import org.hnau.ouroboros.ui.common.EventsState
import org.hnau.ouroboros.ui.common.LoggedState
import org.hnau.ouroboros.ui.common.MemoryState
import org.hnau.ouroboros.ui.common.MessagesState
import org.hnau.ouroboros.ui.common.SettingsState

class LoggedModel(
    scope: CoroutineScope,
    private val skeleton: Skeleton,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val loggedState: LoggedState

        fun attentions(
            settingsOpener: SettingsOpener,
            statusOpener: StatusOpener,
        ): AttentionsModel.Dependencies

        fun status(
            settingsOpener: SettingsOpener,
            messagesOpener: MessagesOpener,
            eventsOpener: EventsOpener,
            memoryOpener: MemoryOpener,
            asyncsOpener: AsyncsOpener,
        ): StatusModel.Dependencies

        fun messages(
            messagesState: MessagesState,
        ): MessagesModel.Dependencies

        fun asyncs(
            asyncsState: AsyncsState,
        ): AsyncsModel.Dependencies

        fun newMessagesDelegate(
            messagesState: MessagesState,
        ): NewMessagesDelegate.Dependencies

        fun memory(
            memoryState: MemoryState,
        ): MemoryModel.Dependencies

        fun events(
            eventsState: EventsState,
        ): EventsModel.Dependencies

        fun settings(
            settingsState: SettingsState,
        ): SettingsModel.Dependencies
    }

    @SealUp(
        variants = [
            Variant(type = AttentionsModel::class),
            Variant(type = StatusModel::class),
            Variant(type = MessagesModel::class),
            Variant(type = MemoryModel::class),
            Variant(type = EventsModel::class),
            Variant(type = AsyncsModel::class),
            Variant(type = SettingsModel::class),
        ],
    )
    interface Element {

        val goBackHandler: GoBackHandler

        companion object
    }

    @SealUp(
        variants = [
            Variant(type = Unit::class, identifier = "attentions"),
            Variant(type = StatusModel.Skeleton::class),
            Variant(type = Unit::class, identifier = "messages"),
            Variant(type = Unit::class, identifier = "memory"),
            Variant(type = Unit::class, identifier = "events"),
            Variant(type = Unit::class, identifier = "asyncs"),
            Variant(type = SettingsModel.Skeleton::class),
        ],
        serializable = true,
    )
    interface ElementSkeleton {

        companion object
    }

    @Serializable
    data class Skeleton(
        val stack: MutableStateFlow<NonEmptyStack<LoggedModelElementSkeleton>> = NonEmptyStack(
            tail = ElementSkeleton.attentions,
        ).toMutableStateFlowAsInitial(),
    )

    private val stackWithModels: StateFlow<NonEmptyStack<SkeletonWithModel<LoggedModelElementSkeleton, LoggedModelElement>>> =
        skeleton
            .stack
            .withModels(
                scope = scope,
                getKey = LoggedModelElementSkeleton::ordinal,
            ) { modelScope, modelSkeleton ->
                createModel(
                    modelScope = modelScope,
                    modelSkeleton = modelSkeleton,
                )
            }

    private val settingsOpener
        get() = SettingsOpener(
            openSettings = { target ->
                skeleton.stack.push(
                    ElementSkeleton.settingsModelSkeleton(
                        SettingsModel.Skeleton.create(
                            target = target,
                            initialMainCircleUserPrompt = dependencies
                                .loggedState
                                .settings
                                .mainCircleUserPrompt
                                .current
                                .state
                                .value,
                        )
                    ),
                )
            },
        )

    private val statusOpener
        get() = StatusOpener(
            openStatus = {
                skeleton.stack.push(
                    ElementSkeleton.statusModelSkeleton(),
                )
            },
        )

    private fun createModel(
        modelScope: CoroutineScope,
        modelSkeleton: LoggedModelElementSkeleton,
    ): LoggedModelElement = modelSkeleton.fold(
        ifAttentions = {
            Element.attentionsModel(
                scope = modelScope,
                dependencies = dependencies.attentions(
                    settingsOpener = settingsOpener,
                    statusOpener = statusOpener,
                ),
            )
        },
        ifStatusModelSkeleton = { statusSkeleton ->
            Element.statusModel(
                scope = modelScope,
                skeleton = statusSkeleton,
                dependencies = dependencies.status(
                    settingsOpener = settingsOpener,
                    messagesOpener = MessagesOpener(
                        openMessages = {
                            skeleton.stack.push(
                                ElementSkeleton.messages,
                            )
                        }
                    ),
                    eventsOpener = EventsOpener(
                        openEvents = {
                            skeleton.stack.push(
                                ElementSkeleton.events,
                            )
                        }
                    ),
                    memoryOpener = MemoryOpener(
                        openMemory = {
                            skeleton.stack.push(
                                ElementSkeleton.memory,
                            )
                        }
                    ),
                    asyncsOpener = AsyncsOpener(
                        openAsyncs = {
                            skeleton.stack.push(
                                ElementSkeleton.asyncs,
                            )
                        }
                    ),
                ),
            )
        },
        ifMessages = {
            Element.messagesModel(
                scope = modelScope,
                dependencies = dependencies.messages(
                    messagesState = dependencies.loggedState.messages,
                ),
            )
        },
        ifMemory = {
            Element.memoryModel(
                scope = modelScope,
                dependencies = dependencies.memory(
                    memoryState = dependencies.loggedState.memory,
                ),
            )
        },
        ifEvents = {
            Element.eventsModel(
                scope = modelScope,
                dependencies = dependencies.events(
                    eventsState = dependencies.loggedState.events,
                ),
            )
        },
        ifAsyncs = {
            Element.asyncsModel(
                scope = modelScope,
                dependencies = dependencies.asyncs(
                    asyncsState = dependencies.loggedState.asyncs,
                ),
            )
        },
        ifSettingsModelSkeleton = { settingsSkeleton ->
            Element.settingsModel(
                scope = modelScope,
                skeleton = settingsSkeleton,
                dependencies = dependencies.settings(
                    settingsState = dependencies.loggedState.settings,
                ),
            )
        },
    )

    val stack: StateFlow<NonEmptyStack<LoggedModelElement>> =
        stackWithModels.modelsOnly(scope)

    val goBackHandler: GoBackHandler = stackWithModels.goBackHandler(
        scope = scope,
        extractGoBackHandler = LoggedModelElement::goBackHandler,
        updateSkeletonStack = skeleton.stack::value::set,
    )

    val newMessages: NewMessagesDelegate = NewMessagesDelegate(
        dependencies = dependencies.newMessagesDelegate(
            messagesState = dependencies.loggedState.messages,
        ),
    )
}
