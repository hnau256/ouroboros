package org.hnau.ouroboros.ui.client.model

import org.hnau.remotestate.common.CallError

fun interface NetworkErrorShower {

    fun show(error: CallError)
}
