plugins {
    id(hnau.plugins.kotlin.serialization.get().pluginId)
    id(hnau.plugins.hnau.kmp.get().pluginId)
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(project(":ui:lib:common"))
                implementation(libs.ktor.client.core)
                implementation(hnau.kotlinx.serialization.json)
            }
        }

        jvmTest {
            dependencies {
                implementation(libs.ktor.client.mock)
                implementation(kotlin("test"))
            }
        }
    }
}
