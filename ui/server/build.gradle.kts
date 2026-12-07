plugins {
    id(hnau.plugins.ksp.get().pluginId)
    id(hnau.plugins.kotlin.serialization.get().pluginId)
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    implementation(hnau.ktor.server.core)
    implementation(libs.bcrypt)

    implementation(project(":ui:common"))
    implementation(libs.remotestate.server)

    implementation(project(":dto"))
    implementation(project(":db"))
    implementation(project(":processor"))
}
