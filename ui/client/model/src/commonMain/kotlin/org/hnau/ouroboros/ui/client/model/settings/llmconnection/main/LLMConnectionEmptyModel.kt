package org.hnau.ouroboros.ui.client.model.settings.llmconnection.main

import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler

class LLMConnectionEmptyModel(
    val openProviderConfig: () -> Unit,
) {

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}