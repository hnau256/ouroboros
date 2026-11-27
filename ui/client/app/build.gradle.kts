plugins {
    id(hnau.plugins.hnau.kmpAndroidWithCompose.get().pluginId)
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                implementation(project(":ui:client:projector"))
                implementation(project(":ui:client:model"))
                implementation(hnau.commons.app.model)
            }
        }
        desktopMain {
            dependencies {
                implementation(hnau.ktor.client.cio)
            }
        }
    }
}

compose.desktop {
    application {
        mainClass = "org.hnau.bagent.ui.client.app.DesktopAppKt"
    }
}
