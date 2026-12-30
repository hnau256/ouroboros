plugins {
    id(hnau.plugins.kotlin.serialization.get().pluginId)
    id(hnau.plugins.ksp.get().pluginId)
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    implementation(project(":dto"))
    implementation(project(":dialog:api"))
    implementation(libs.koog.agents)
    implementation(libs.koog.deepseek.client)
    implementation(libs.koog.ollama.client)
}
