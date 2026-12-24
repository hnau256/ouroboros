plugins {
    id(hnau.plugins.hnau.jvmAndroidApp.get().pluginId)
}

android {
    namespace = "org.hnau.ouroboros.ui.client.android"

    defaultConfig {
        applicationId = "org.hnau.ouroboros.client"
    }
}

dependencies {
    implementation(hnau.kotlinx.io)
    implementation(hnau.ktor.client.core)
    implementation(hnau.ktor.client.cio)
    implementation(hnau.commons.app.model)
    implementation(hnau.commons.app.projector)
    implementation(project(":ui:client:app"))
    implementation(project(":ui:client:model"))
    implementation(project(":ui:client:projector"))
}
