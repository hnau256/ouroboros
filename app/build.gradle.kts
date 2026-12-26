plugins {
    application
    id(hnau.plugins.ksp.get().pluginId)
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

application {
    mainClass = "org.hnau.ouroboros.app.MainKt"
}

dependencies {
    implementation(hnau.ktor.server.core)
    implementation(hnau.ktor.server.cio)

    implementation(project(":dto"))
    implementation(project(":db"))
    implementation(project(":processor:api"))
    implementation(project(":processor:impl"))
    implementation(project(":ui:common"))
    implementation(project(":ui:server"))
}

dependencies {
    testImplementation(hnau.ktor.client.cio)
    testImplementation(libs.remotestate.client)
    testImplementation(libs.bcrypt)
}
