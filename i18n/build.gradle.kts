plugins {
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    implementation(project(":llm:impl"))
    implementation(project(":processor"))
    implementation(project(":memory:api"))
    implementation(project(":dto"))
}
