package org.hnau.ouroboros.ui.client.model.settings

data class SettingsOpener(
    val openSettings: (target: SettingsTab?) -> Unit,
)
