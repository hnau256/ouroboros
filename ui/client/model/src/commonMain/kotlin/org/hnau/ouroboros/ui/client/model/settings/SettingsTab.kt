package org.hnau.ouroboros.ui.client.model.settings

import org.hnau.commons.gen.enumvalues.annotations.EnumValues
import org.hnau.commons.gen.fold.annotations.Fold

@Fold
@EnumValues(
    serializable = true,
)
enum class SettingsTab { LLMConfig, MainCircleUserPrompt }