plugins {
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    implementation(project(":dialog:api"))
    implementation(project(":llm:impl"))
    implementation(project(":dto"))
    implementation(libs.koog.agents)
    implementation(libs.koog.deepseek.client)
}
