plugins {
    id(hnau.plugins.kotlin.serialization.get().pluginId)
    id(hnau.plugins.ksp.get().pluginId)
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    implementation(project(":processor:api"))
    implementation(project(":dto"))
    implementation(project(":db"))
    implementation(project(":koog"))
    implementation(libs.koog.agents)
    implementation(hnau.kotlinx.serialization.json)
}
