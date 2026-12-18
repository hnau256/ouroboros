package org.hnau.bagent.ui.client.model.settings

data class SettingsPageOpener(
    val openSettingsPage: (SettingsPageSkeleton) -> Unit,
)