plugins {
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    implementation(libs.ktor.server.core)

    implementation(project(":ui:lib:common"))
    implementation(project(":ui:lib:server"))
    implementation(project(":ui:common"))

    implementation(project(":dto"))
    implementation(project(":db"))
}
