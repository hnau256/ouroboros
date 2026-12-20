package org.hnau.ouroboros.ui.client.model.settings

data class SettingsPageOpener(
    val openSettingsPage: (SettingsModelElementSkeletonPage) -> Unit,
)