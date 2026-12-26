plugins {
    id(hnau.plugins.ksp.get().pluginId)
    id(hnau.plugins.kotlin.serialization.get().pluginId)
    id(hnau.plugins.hnau.kmp.get().pluginId)
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                implementation(project(":dto"))
                implementation(project(":processor:api"))
                implementation(libs.remotestate.common)
                implementation(hnau.kotlinx.serialization.json)
            }
        }
    }
}
