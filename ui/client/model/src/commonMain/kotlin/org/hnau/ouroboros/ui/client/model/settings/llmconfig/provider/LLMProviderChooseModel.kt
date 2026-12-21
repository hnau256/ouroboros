package org.hnau.ouroboros.ui.client.model.settings.llmconfig.provider

import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.ouroboros.ui.client.model.settings.llmconfig.LLMConnectionConfigType

data class LLMProviderChooseModel(
    val onChoose: (LLMConnectionConfigType) -> Unit,
) {

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}