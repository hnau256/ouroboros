package org.hnau.bagent.i18n

import org.hnau.bagent.llm.impl.KoogLLM

data class Strings(
    val koog: KoogLLM.Strings = KoogLLM.Strings(
        emptyAnswer = "LLM returned an empty answer",
        requestFailed = { reason -> "LLM request failed: $reason" },
    ),
)
