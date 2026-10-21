plugins {
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    api(project(":ui:lib:server"))
    api(project(":ui:common"))

    testImplementation(project(":ui:lib:client"))
    testImplementation(libs.ktor.client.cio)
}
