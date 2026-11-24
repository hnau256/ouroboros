plugins {
    id(hnau.plugins.kotlin.serialization.get().pluginId)
    id(hnau.plugins.hnau.kmp.get().pluginId)
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(project(":ui:lib:common"))
                api(hnau.ktor.client.core)
                implementation(hnau.kotlinx.serialization.json)
            }
        }

        jvmTest {
            dependencies {
                implementation(hnau.ktor.client.mock)
                implementation(kotlin("test"))
            }
        }
    }
}
