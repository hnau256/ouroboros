package org.hnau.bagent.ui.lib

import kotlinx.serialization.KSerializer

interface ApiHandle<O> {

    val responseSerializer: KSerializer<O>
}
