plugins {
    id(hnau.plugins.hnau.kmp.get().pluginId)
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(project(":ui:lib:client"))
                implementation(project(":ui:common"))
                api(libs.remotestate.client)
            }
        }
    }
}
