plugins {
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    api(project(":dto"))
    implementation(libs.koog.agents)
    implementation(libs.koog.deepseek.client)
    implementation(libs.koog.ollama.client)
}
