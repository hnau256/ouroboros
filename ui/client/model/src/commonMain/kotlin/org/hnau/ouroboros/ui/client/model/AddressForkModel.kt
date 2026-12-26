package org.hnau.ouroboros.ui.client.model

import arrow.core.None
import arrow.core.Some
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.preferences.Preference
import org.hnau.commons.app.model.preferences.Preferences
import org.hnau.commons.app.model.preferences.mapOption
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.coroutines.flow.state.derivedStateFlowOf
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.foldNullable
import org.hnau.commons.kotlin.getOrInit
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.toAccessor
import org.hnau.ouroboros.ui.client.model.address.AddressModel
import org.hnau.ouroboros.ui.client.model.server.ServerAddress

class AddressForkModel(
    scope: CoroutineScope,
    private val skeleton: Skeleton,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val preferences: Preferences

        fun address(
            serverAddress: Preference<ServerAddress?>,
        ): AddressModel.Dependencies

        fun remote(
            serverAddress: ServerAddress,
        ): RemoteModel.Dependencies
    }

    @Serializable
    data class Skeleton(
        var address: AddressModel.Skeleton? = null,
        var remote: RemoteModel.Skeleton? = null,
    )

    @SealUp(
        variants = [
            Variant(type = AddressModel::class),
            Variant(type = RemoteModel::class),
        ],
    )
    interface State {

        val goBackHandler: GoBackHandler

        companion object
    }

    private val serverAddressPreference: Preference<ServerAddress?> = dependencies
        .preferences["server_address"]
        .mapOption(
            scope = scope,
            mapper = Mapper(
                direct = { rawOrNone ->
                    rawOrNone
                        .getOrNull()
                        ?.let(ServerAddress::parseOrNull)
                },
                reverse = { serverAddressOrNull ->
                    serverAddressOrNull
                        ?.let { serverAddress -> Some(serverAddress.url) }
                        ?: None
                },
            ),
        )

    val state: StateFlow<AddressForkModelState> = serverAddressPreference
        .value
        .mapWithScope(scope) { scope, serverAddressOrNull ->
            serverAddressOrNull.foldNullable(
                ifNull = {
                    State.addressModel(
                        scope = scope,
                        skeleton = skeleton::address
                            .toAccessor()
                            .getOrInit { AddressModel.Skeleton() },
                        dependencies = dependencies.address(
                            serverAddress = serverAddressPreference,
                        ),
                    )
                },
                ifNotNull = { serverAddress ->
                    State.remoteModel(
                        scope = scope,
                        skeleton = skeleton::remote
                            .toAccessor()
                            .getOrInit { RemoteModel.Skeleton() },
                        dependencies = dependencies.remote(
                            serverAddress = serverAddress,
                        ),
                    )
                },
            )
        }

    val goBackHandler: GoBackHandler = derivedStateFlowOf(scope) {
        state.state.goBackHandler.state
    }
}
