plugins {
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    implementation(project(":dto"))
    implementation(project(":task"))
    implementation(project(":db"))
    implementation(project(":processor"))
    implementation(project(":llm"))
    implementation(project(":tools"))
}
