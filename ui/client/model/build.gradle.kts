plugins {
    id(hnau.plugins.ksp.get().pluginId)
    id(hnau.plugins.kotlin.serialization.get().pluginId)
    id(hnau.plugins.hnau.kmpAndroid.get().pluginId)
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                implementation(project(":dto"))
                implementation(project(":processor:api"))
                implementation(project(":ui:common"))
                implementation(libs.remotestate.client)
                implementation(hnau.commons.app.model)
            }
        }
    }
}
