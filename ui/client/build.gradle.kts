plugins {
    id(hnau.plugins.hnau.kmp.get().pluginId)
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                implementation(project(":ui:common"))
                api(libs.remotestate.client)
            }
        }
    }
}
