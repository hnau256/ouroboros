plugins {
    id(hnau.plugins.ksp.get().pluginId)
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    api(project(":llm:api"))
    implementation(project(":i18n"))
    implementation(libs.koog.agents)
    implementation(libs.koog.deepseek.client)
    implementation(libs.koog.ollama.client)
}
