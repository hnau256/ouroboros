plugins {
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    implementation(project(":ui:lib:common"))
    implementation(libs.ktor.server.core)
    implementation(hnau.kotlinx.serialization.json)
}
