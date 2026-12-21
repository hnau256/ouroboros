package org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider

import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler

data class LLMProviderChooseModel(
    val onChoose: (LLMProviderType) -> Unit,
) {

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}