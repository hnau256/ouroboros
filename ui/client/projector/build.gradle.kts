plugins {
    id(hnau.plugins.ksp.get().pluginId)
    id(hnau.plugins.hnau.kmpAndroidWithCompose.get().pluginId)
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(project(":ui:client:model"))
                api(hnau.commons.app.projector)
                api(libs.remotestate.utils.ui)
            }
        }
    }
}
