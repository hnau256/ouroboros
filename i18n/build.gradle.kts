plugins {
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    implementation(project(":llm:impl"))
    implementation(project(":processor"))
}
