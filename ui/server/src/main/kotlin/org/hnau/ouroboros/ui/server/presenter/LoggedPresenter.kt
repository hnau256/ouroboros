package org.hnau.ouroboros.ui.server.presenter

import kotlinx.coroutines.CoroutineScope
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.ouroboros.processor.api.UserProcessor
import org.hnau.ouroboros.processor.api.async.AsyncInfo
import org.hnau.ouroboros.processor.api.circle.MainCircle
import org.hnau.ouroboros.processor.api.memory.MemoryRecord
import org.hnau.ouroboros.processor.api.memory.MemoryRecordAge
import org.hnau.ouroboros.ui.common.AsyncsState
import org.hnau.ouroboros.ui.common.LoggedState
import org.hnau.ouroboros.ui.common.MemoryState
import org.hnau.ouroboros.ui.common.MessagesState
import org.hnau.remotestate.common.toRemoteMap
import org.hnau.remotestate.common.toRemoteState

class LoggedPresenter internal constructor(
    scope: CoroutineScope,
    dependencies: Dependencies,
    logout: suspend () -> Unit,
) {

    @Pipe
    interface Dependencies {

        val userProcessor: UserProcessor

        fun settings(): SettingsPresenter.Dependencies
    }

    internal val state: LoggedState = LoggedState(
        mainCircleState = dependencies
            .userProcessor
            .mainCircle
            .state
            .mapState(
                scope = scope,
                transform = MainCircle.State::toMainCircleState,
            )
            .toRemoteState(),
        settings = SettingsPresenter(
            scope = scope,
            dependencies = dependencies.settings(),
            logout = logout,
        ).state,
        memory = MemoryState(
            records = dependencies
                .userProcessor
                .mainCircle
                .memory
                .records
                .mapState(scope) { records ->
                    MemoryRecordAge
                        .entries
                        .flatMap { age ->
                            records[age].map { record -> record to age }
                        }
                        .toMap()
                }
                .toRemoteMap(),
        ),
        messages = MessagesState(
            unreadMessages = dependencies
                .userProcessor
                .mailbox
                .messages
                .mapState(scope) { messages ->
                    messages.associate { (val timestamp, val message = value) ->
                        timestamp to message.markDown
                    }
                }
                .toRemoteMap(),
            sendMessage = { message ->
                dependencies
                    .userProcessor
                    .mainCircle
                    .memory
                    .addNewRecord(
                        MemoryRecord(
                            content = "Message from user: $message"
                        )
                    )
            },
            markAllAsRead = {
                dependencies
                    .userProcessor
                    .mailbox
                    .markAllAsRead()
            },
        ),
        asyncs = AsyncsState(
            active = dependencies
                .userProcessor
                .mainCircle
                .asyncs
                .mapState(scope) { asyncs ->
                    asyncs.map(AsyncInfo::toAsyncState)
                }
                .toRemoteState(),
        ),
        attentions = dependencies
            .userProcessor
            .attentions
            .mapState(scope) { attentions ->
                attentions.mapValues { (_, attention) ->
                    attention.toAttentionState()
                }
            }
            .toRemoteMap(),
    )
}
