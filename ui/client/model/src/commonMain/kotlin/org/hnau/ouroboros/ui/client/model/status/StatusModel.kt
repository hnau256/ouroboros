package org.hnau.ouroboros.ui.client.model.status

import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.ui.client.model.events.EventsOpener
import org.hnau.ouroboros.ui.client.model.settings.SettingsOpener
import org.hnau.ouroboros.ui.common.LoggedState

class StatusModel(
    scope: CoroutineScope,
    skeleton: Skeleton,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val settingsOpener: SettingsOpener

        val eventsOpener: EventsOpener

        val loggedState: LoggedState

        fun mainCircleState(): MainCircleStateModel.Dependencies

        fun messagesInfo(): MessagesInfoModel.Dependencies

        fun eventsInfo(): EventsInfoModel.Dependencies

        fun memoryInfo(): MemoryInfoModel.Dependencies

        fun asyncsInfo(): AsyncsInfoModel.Dependencies

        fun message(): MessageModel.Dependencies
    }

    @Serializable
    data class Skeleton(
        val message: MessageModel.Skeleton = MessageModel.Skeleton(),
    )

    val mainCircleState = MainCircleStateModel(
        scope = scope,
        dependencies = dependencies.mainCircleState(),
    )

    val messagesInfo = MessagesInfoModel(
        scope = scope,
        dependencies = dependencies.messagesInfo(),
    )

    val eventsInfo = EventsInfoModel(
        scope = scope,
        dependencies = dependencies.eventsInfo(),
    )

    val memoryInfo = MemoryInfoModel(
        scope = scope,
        dependencies = dependencies.memoryInfo(),
    )

    val asyncsInfo = AsyncsInfoModel(
        scope = scope,
        dependencies = dependencies.asyncsInfo(),
    )

    val message = MessageModel(
        scope = scope,
        dependencies = dependencies.message(),
        skeleton = skeleton.message,
    )

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}
