plugins {
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    implementation(project(":memory:api"))
    implementation(project(":db"))
    implementation(project(":dto"))
    implementation(hnau.kotlinx.serialization.json)
}
