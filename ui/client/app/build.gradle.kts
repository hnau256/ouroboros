plugins {
    id(hnau.plugins.hnau.kmpAndroidWithCompose.get().pluginId)
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                implementation(project(":ui:client:model"))
                implementation(project(":ui:client:projector"))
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
