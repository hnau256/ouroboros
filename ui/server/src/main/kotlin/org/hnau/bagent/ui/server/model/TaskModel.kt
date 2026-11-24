package org.hnau.bagent.ui.server.model

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.toOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.bagent.db.TaskStorage
import org.hnau.bagent.db.toTaskState
import org.hnau.bagent.dto.task.TaskId
import org.hnau.bagent.dto.task.TaskState
import org.hnau.bagent.dto.task.foldRaw
import org.hnau.bagent.ui.common.TaskStateState
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.coroutines.flow.state.Stickable
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.stateFlow
import org.hnau.commons.kotlin.coroutines.flow.state.stick
import org.hnau.remotestate.toRemoteState
import org.hnau.bagent.ui.common.TaskState as UITaskState

class TaskModel(
    scope: CoroutineScope,
    private val task: TaskStorage,
) {

    val state: UITaskState = UITaskState(
        title = task.taskId.let(TaskId.stringMapper.reverse),
        state = task
            .record
            .mapState(scope) { record ->
                record.toTaskState(
                    taskMediator = task,
                )
            }
            .stick(scope, ::createTaskStateStickable)
            .toRemoteState(),
    )

    private fun createTaskStateStickable(
        scope: CoroutineScope,
        initial: TaskState,
    ): Stickable<TaskState, TaskStateState> = initial
        .toNotArchived()
        .fold(
            ifEmpty = ::createArchivedStickable,
            ifSome = { notArchived -> createNotArchivedStickable(scope, notArchived) },
        )

    private fun createArchivedStickable(): Stickable<TaskState, TaskStateState> = Stickable(
        tryUpdateValue = { next -> next.toNotArchived().isNone() },
        result = TaskStateState.Archived(
            unarchive = { task.setArchived(false) },
        ),
    )

    private fun createNotArchivedStickable(
        scope: CoroutineScope,
        initial: NotArchivedTaskState,
    ): Stickable<TaskState, TaskStateState> = Stickable.stateFlow(
        initial = initial,
        tryUseNext = { next: TaskState -> next.toNotArchived() },
        createResult = { notArchivedState: StateFlow<NotArchivedTaskState> ->
            TaskStateState.Active(
                archive = { task.setArchived(true) },
                state = notArchivedState
                    .stick(scope, ::createActiveStateStickable)
                    .toRemoteState(),
            )
        },
    )

    private fun createActiveStateStickable(
        scope: CoroutineScope,
        initial: NotArchivedTaskState,
    ): Stickable<NotArchivedTaskState, TaskStateState.Active.State> = initial.fold(
        ifLlm = {
            Stickable(
                tryUpdateValue = { next ->
                    next.fold(
                        ifLlm = { true },
                        ifTools = { false },
                        ifUser = { false },
                    )
                },
                result = TaskStateState.Active.State.LLM,
            )
        },
        ifUser = { user ->
            Stickable.stateFlow(
                initial = user,
                tryUseNext = { next: NotArchivedTaskState ->
                    next.fold(
                        ifLlm = { None },
                        ifTools = { None },
                        ifUser = ::Some,
                    )
                },
                createResult = { users: StateFlow<TaskState.User> ->
                    TaskStateState.Active.State.User(
                        addMessage = { message -> users.value.addMessage(message) },
                    )
                },
            )
        },
        ifTools = { tools ->
            val calls = tools.tools.map(TaskState.Tools.Tool::call)
            Stickable.stateFlow(
                initial = tools,
                tryUseNext = { next: NotArchivedTaskState ->
                    next.fold(
                        ifLlm = { None },
                        ifTools = { nextTools ->
                            nextTools
                                .takeIf { it.tools.map(TaskState.Tools.Tool::call) == calls }
                                .toOption()
                        },
                        ifUser = { None },
                    )
                },
                createResult = { toolsStates: StateFlow<TaskState.Tools> ->
                    TaskStateState.Active.State.Tools(
                        tools = tools.tools.mapIndexed { index, tool ->
                            TaskStateState.Active.State.Tools.Tool(
                                call = tool.call,
                                state = toolsStates
                                    .mapState(scope) { toolsState -> toolsState.tools[index].state }
                                    .stick(scope) { _, initial ->
                                        createToolStateStickable(initial)
                                    }
                                    .toRemoteState(),
                            )
                        },
                    )
                },
            )
        },
    )

    private fun createToolStateStickable(
        initial: TaskState.Tools.Tool.State,
    ): Stickable<TaskState.Tools.Tool.State, TaskStateState.Active.State.Tools.Tool.State> =
        initial.foldRaw(
            ifWaitingForApprove = { waitingForApprove ->
                Stickable.stateFlow(
                    initial = waitingForApprove,
                    tryUseNext = { next: TaskState.Tools.Tool.State ->
                        next.foldRaw(
                            ifDone = { None },
                            ifExecuting = { None },
                            ifWaitingForApprove = ::Some,
                        )
                    },
                    createResult = { waitings: StateFlow<TaskState.Tools.Tool.State.WaitingForApprove> ->
                        TaskStateState.Active.State.Tools.Tool.State.WaitingForApprove(
                            approve = { waitings.value.approve() },
                            decline = { comment -> waitings.value.decline(comment) },
                        )
                    },
                )
            },
            ifExecuting = {
                Stickable(
                    tryUpdateValue = { next ->
                        next.foldRaw(
                            ifDone = { false },
                            ifExecuting = { true },
                            ifWaitingForApprove = { false },
                        )
                    },
                    result = TaskStateState.Active.State.Tools.Tool.State.Executing,
                )
            },
            ifDone = { done ->
                Stickable(
                    tryUpdateValue = { next -> next == done },
                    result = TaskStateState.Active.State.Tools.Tool.State.Done(
                        response = done.response,
                    ),
                )
            },
        )

    @SealUp(
        variants = [
            Variant(
                type = TaskState.LLM::class,
                identifier = "llm",
                wrapperClassName = "LLM",
                wrappedValuePropertyName = "state",
            ),
            Variant(
                type = TaskState.Tools::class,
                identifier = "tools",
                wrapperClassName = "Tools",
                wrappedValuePropertyName = "state",
            ),
            Variant(
                type = TaskState.User::class,
                identifier = "user",
                wrapperClassName = "User",
                wrappedValuePropertyName = "state",
            ),
        ],
        sealedInterfaceName = "NotArchivedTaskState",
        ordinal = false,
        factoryMethods = false,
    )
    interface NotArchived
}

private fun TaskState.toNotArchived(): Option<NotArchivedTaskState> = foldRaw(
    ifArchived = { None },
    ifLLM = { llm -> Some(NotArchivedTaskState.LLM(llm)) },
    ifTools = { tools -> Some(NotArchivedTaskState.Tools(tools)) },
    ifUser = { user -> Some(NotArchivedTaskState.User(user)) },
)
