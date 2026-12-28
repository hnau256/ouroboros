package org.hnau.ouroboros.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.projector.uikit.bubble.BubblesShower
import org.hnau.commons.app.projector.uikit.state.StateContent
import org.hnau.commons.app.projector.uikit.transition.TransitionSpec
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.ouroboros.ui.client.model.AddressForkModel
import org.hnau.ouroboros.ui.client.model.fold
import org.hnau.ouroboros.ui.client.projector.address.AddressProjector

class AddressForkProjector(
    scope: CoroutineScope,
    model: AddressForkModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings

        val bubblesShower: BubblesShower

        fun address(
            strings: AddressProjector.Strings,
        ): AddressProjector.Dependencies

        fun remote(
            strings: RemoteProjector.Strings,
        ): RemoteProjector.Dependencies
    }

    data class Strings(
        val address: AddressProjector.Strings = AddressProjector.Strings(),
        val remote: RemoteProjector.Strings = RemoteProjector.Strings(),
    )

    @SealUp(
        variants = [
            Variant(type = AddressProjector::class),
            Variant(type = RemoteProjector::class),
        ],
    )
    interface Element {

        @Composable
        fun Content(
            contentPadding: PaddingValues,
        )

        companion object
    }

    private val state: StateFlow<AddressForkProjectorElement> = model
        .state
        .mapWithScope(scope) { scope, state ->
            state.fold(
                ifAddressModel = { addressModel ->
                    Element.addressProjector(
                        AddressProjector(
                            scope = scope,
                            model = addressModel,
                            dependencies = dependencies.address(
                                strings = dependencies.strings.address,
                            ),
                        ),
                    )
                },
                ifRemoteModel = { remoteModel ->
                    Element.remoteProjector(
                        RemoteProjector(
                            scope = scope,
                            model = remoteModel,
                            dependencies = dependencies.remote(
                                strings = dependencies.strings.remote,
                            ),
                        ),
                    )
                },
            )
        }

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        state
            .collectAsState()
            .value
            .StateContent(
                label = "address_or_remote",
                transitionSpec = TransitionSpec.rememberCrossfade(),
                contentKey = AddressForkProjectorElement::ordinal,
            ) { stateProjector ->
                stateProjector.Content(
                    contentPadding = contentPadding,
                )
            }
    }
}
