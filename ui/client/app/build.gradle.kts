plugins {
    id(hnau.plugins.hnau.kmpAndroidWithCompose.get().pluginId)
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                implementation(project(":ui:client:projector"))
                implementation(project(":ui:client:model"))
                implementation(project(":ui:common"))
                implementation(hnau.commons.app.model)
                implementation(hnau.commons.app.projector)
                implementation(hnau.kotlinx.io)
                implementation(hnau.ktor.client.core)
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
        mainClass = "org.hnau.ouroboros.ui.client.app.DesktopAppKt"
    }
}
