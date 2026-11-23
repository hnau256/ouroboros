package org.hnau.bagent.ui.common

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import org.hnau.bagent.dto.task.TaskId
import org.hnau.bagent.ui.common.auth.Authorized
import org.hnau.bagent.ui.common.auth.AuthorizedResult
import org.hnau.bagent.ui.common.auth.Login
import org.hnau.bagent.ui.common.auth.Password
import org.hnau.bagent.ui.common.auth.SessionToken
import org.hnau.bagent.ui.lib.ApiHandle

@Serializable
sealed interface BAgentApiHandle<O> : ApiHandle<O> {

    @Serializable
    @SerialName("auth_by_login_and_password")
    data class AuthByLoginAndPassword(
        val login: Login,
        val password: Password,
    ) : BAgentApiHandle<AuthByLoginAndPassword.Response> {

        @Serializable
        sealed interface Response {

            @Serializable
            @SerialName("success")
            data class Success(
                val sessionToken: SessionToken,
            ) : Response

            @Serializable
            @SerialName("unknown_credentials")
            data object UnknownCredentials : Response
        }

        override val responseSerializer: KSerializer<Response>
            get() = Response.serializer()
    }

    @Serializable
    @SerialName("get_last_task_message")
    data class GetLastTaskMessage(
        val taskId: Authorized<TaskId>,
    ) : BAgentApiHandle<AuthorizedResult<Int>> {

        override val responseSerializer: KSerializer<AuthorizedResult<Int>> =
            AuthorizedResult.serializer(Int.serializer())
    }
}
