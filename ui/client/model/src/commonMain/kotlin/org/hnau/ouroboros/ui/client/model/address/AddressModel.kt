package org.hnau.ouroboros.ui.client.model.address

import arrow.core.None
import arrow.core.left
import arrow.core.raise.either
import arrow.core.right
import arrow.core.toNonEmptyListOrThrow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.app.model.input.InputModel
import org.hnau.commons.app.model.input.InputSkeleton
import org.hnau.commons.app.model.input.InputType
import org.hnau.commons.app.model.input.factory.InputModelFactory
import org.hnau.commons.app.model.input.factory.createModel
import org.hnau.commons.app.model.input.factory.createSkeleton
import org.hnau.commons.app.model.input.factory.toInputModelFactory
import org.hnau.commons.app.model.input.parser.ParsingMapper
import org.hnau.commons.app.model.preferences.Preference
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.actionOrInProgressIfExecuting
import org.hnau.commons.kotlin.coroutines.fold
import org.hnau.commons.kotlin.coroutines.flow.state.derivedStateFlowOf
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.ui.client.model.server.ServerAddress
import org.hnau.ouroboros.ui.client.model.server.ServerHost
import org.hnau.ouroboros.ui.client.model.server.ServerPort
import org.hnau.ouroboros.ui.client.model.server.ServerProtocol

class AddressModel(
    scope: CoroutineScope,
    skeleton: Skeleton,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val serverAddress: Preference<ServerAddress?>
    }

    @Serializable
    data class Skeleton(
        val protocol: InputSkeleton<ServerProtocol, ServerProtocol> = protocolInputFactory.createSkeleton(
            value = ServerProtocol.Ws,
            useValueAsInitial = true,
        ),
        val host: InputSkeleton<String, ServerHost> = InputSkeleton(
            initialValue = None,
            state = "".toMutableStateFlowAsInitial(),
        ),
        val port: InputSkeleton<String, ServerPort> = portInputFactory.createSkeleton(
            value = ServerPort.default,
            useValueAsInitial = true,
        ),
    )

    val protocol: InputModel<ServerProtocol, ServerProtocol, Nothing, InputType.Variant<ServerProtocol>> =
        protocolInputFactory.createModel(
            scope = scope,
            skeleton = skeleton.protocol,
        )

    val host: InputModel<String, ServerHost, ServerHost.Error, InputType.Edit> =
        hostInputFactory.createModel(
            scope = scope,
            skeleton = skeleton.host,
        )

    val port: InputModel<String, ServerPort, ServerPort.Error, InputType.Edit> =
        portInputFactory.createModel(
            scope = scope,
            skeleton = skeleton.port,
        )

    private val addressOrNull: StateFlow<ServerAddress?> = derivedStateFlowOf(scope) {
        either {
            ServerAddress(
                protocol = protocol.valueOrError.state.bind(),
                host = host.valueOrError.state.bind(),
                port = port.valueOrError.state.bind(),
            )
        }.getOrNull()
    }

    val save: StateFlow<ActionOrElse<Unit, CancelOrInProgress.InProgress>?> =
        addressOrNull.flatMapWithScope(scope) { scope, addressOrNull ->
            addressOrNull.foldNullable(
                ifNull = { null.toMutableStateFlowAsInitial() },
                ifNotNull = { address ->
                    actionOrInProgressIfExecuting(scope) {
                        dependencies.serverAddress.update(address)
                    }
                },
            )
        }

    fun saveIfAvailable() {
        save.value?.fold(
            ifAction = { save -> save(Unit) },
            ifElse = {},
        )
    }

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler

    companion object {

        private val protocolInputFactory: InputModelFactory<ServerProtocol, ServerProtocol, Nothing, InputType.Variant<ServerProtocol>> =
            InputType
                .Variant(
                    variants = ServerProtocol.entries.toNonEmptyListOrThrow(),
                )
                .toInputModelFactory()

        private val hostInputFactory: InputModelFactory<String, ServerHost, ServerHost.Error, InputType.Edit> =
            InputType.Edit.toInputModelFactory(
                parsingMapper = ParsingMapper(
                    encode = ServerHost::value,
                    parse = { raw ->
                        ServerHost
                            .createOrError(raw)
                            .fold(
                                ifLeft = { error -> error.left() },
                                ifRight = { host -> host.right() },
                            )
                    },
                ),
            )

        private val portInputFactory: InputModelFactory<String, ServerPort, ServerPort.Error, InputType.Edit> =
            InputType.Edit.toInputModelFactory(
                parsingMapper = ParsingMapper(
                    encode = { port -> port.value.toString() },
                    parse = { raw ->
                        ServerPort
                            .createOrError(raw)
                            .fold(
                                ifLeft = { error -> error.left() },
                                ifRight = { port -> port.right() },
                            )
                    },
                ),
            )
    }
}
