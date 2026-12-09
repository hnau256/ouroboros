plugins {
    id(hnau.plugins.ksp.get().pluginId)
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    implementation(project(":dto"))
    implementation(project(":db"))
    implementation(project(":i18n"))
    implementation(project(":koog"))
    implementation(libs.koog.agents)
    implementation(hnau.kotlinx.serialization.json)
}
