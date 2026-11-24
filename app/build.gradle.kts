plugins {
    id(hnau.plugins.ksp.get().pluginId)
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    implementation(hnau.ktor.server.core)
    implementation(hnau.ktor.server.cio)

    implementation(project(":dto"))
    implementation(project(":db"))
    implementation(project(":i18n"))
    implementation(project(":llm"))
    implementation(project(":ui:common"))
    implementation(project(":ui:server"))
}
