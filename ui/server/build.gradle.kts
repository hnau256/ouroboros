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
    implementation(libs.koog.agents)

    implementation(project(":dto"))
    implementation(project(":db"))
    implementation(project(":koog"))
    implementation(project(":processor:api"))
    implementation(project(":processor:impl"))
}
