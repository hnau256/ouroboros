plugins {
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    implementation(project(":dialog:api"))
    implementation(project(":memory:api"))
    implementation(project(":dto"))
}
