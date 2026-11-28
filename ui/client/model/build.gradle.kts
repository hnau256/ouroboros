plugins {
    id(hnau.plugins.ksp.get().pluginId)
    id(hnau.plugins.kotlin.serialization.get().pluginId)
    id(hnau.plugins.hnau.kmpAndroid.get().pluginId)
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(project(":ui:common"))
                api(libs.remotestate.client)
                api(libs.remotestate.utils.core)
                api(hnau.commons.app.model)
            }
        }
    }
}
