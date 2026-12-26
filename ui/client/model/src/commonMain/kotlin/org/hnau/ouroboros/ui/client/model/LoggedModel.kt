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
import org.hnau.ouroboros.ui.client.model.main.MainModel
import org.hnau.ouroboros.ui.client.model.memory.MemoryModel
import org.hnau.ouroboros.ui.client.model.memory.MemoryOpener
import org.hnau.ouroboros.ui.client.model.messages.MessagesModel
import org.hnau.ouroboros.ui.client.model.messages.MessagesOpener
import org.hnau.ouroboros.ui.client.model.settings.SettingsModel
import org.hnau.ouroboros.ui.client.model.settings.SettingsOpener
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

        fun main(
            settingsOpener: SettingsOpener,
            messagesOpener: MessagesOpener,
            memoryOpener: MemoryOpener,
        ): MainModel.Dependencies

        fun messages(
            messagesState: MessagesState,
        ): MessagesModel.Dependencies

        fun newMessagesDelegate(
            messagesState: MessagesState,
        ): NewMessagesDelegate.Dependencies

        fun memory(
            memoryState: MemoryState,
        ): MemoryModel.Dependencies

        fun settings(
            settingsState: SettingsState,
        ): SettingsModel.Dependencies
    }

    @SealUp(
        variants = [
            Variant(type = MainModel::class),
            Variant(type = MessagesModel::class),
            Variant(type = MemoryModel::class),
            Variant(type = SettingsModel::class),
        ],
    )
    interface Element {

        val goBackHandler: GoBackHandler

        companion object
    }

    @SealUp(
        variants = [
            Variant(type = MainModel.Skeleton::class),
            Variant(type = Unit::class, identifier = "messages"),
            Variant(type = Unit::class, identifier = "memory"),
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
            tail = ElementSkeleton.mainModelSkeleton(),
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

    private fun createModel(
        modelScope: CoroutineScope,
        modelSkeleton: LoggedModelElementSkeleton,
    ): LoggedModelElement = modelSkeleton.fold(
        ifMainModelSkeleton = { mainSkeleton ->
            Element.mainModel(
                scope = modelScope,
                skeleton = mainSkeleton,
                dependencies = dependencies.main(
                    settingsOpener = settingsOpener,
                    messagesOpener = MessagesOpener(
                        openMessages = {
                            skeleton.stack.push(
                                ElementSkeleton.messages,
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
        }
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