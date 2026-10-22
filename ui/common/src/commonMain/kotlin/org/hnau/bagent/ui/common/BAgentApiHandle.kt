package org.hnau.bagent.ui.common

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import org.hnau.bagent.dto.task.TaskId
import org.hnau.bagent.ui.lib.ApiHandle
import org.hnau.commons.gen.fold.annotations.Fold

@Fold(dispatchTypeParameter = "O")
@Serializable
sealed interface BAgentApiHandle<O> : ApiHandle<O> {

    @Serializable
    @SerialName("get_last_task_message")
    data class GetLastTaskMessage(
        val taskId: TaskId,
    ) : BAgentApiHandle<Int> {

        override val responseSerializer: KSerializer<Int>
            get() = Int.serializer()
    }

    companion object {

        @Suppress("UNCHECKED_CAST")
        val serializer: KSerializer<BAgentApiHandle<*>> =
            serializer(typeSerial0 = Unit.serializer()) as KSerializer<BAgentApiHandle<*>>
    }
}
