plugins {
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    api(project(":ui:lib:common"))
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.cio)
    implementation(hnau.kotlinx.serialization.json)
}
