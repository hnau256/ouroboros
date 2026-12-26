plugins {
    id(hnau.plugins.ksp.get().pluginId)
    id(hnau.plugins.hnau.kmpAndroidWithCompose.get().pluginId)
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                implementation(project(":dto"))
                implementation(project(":processor:api"))
                implementation(project(":ui:client:model"))
                implementation(project(":ui:common"))
                implementation(hnau.commons.app.projector)
                implementation(libs.remotestate.common)
                implementation(libs.remotestate.utils.ui)
            }
        }
    }
}
