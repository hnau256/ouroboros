plugins {
    id(hnau.plugins.ksp.get().pluginId)
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    implementation(project(":dto"))
    implementation(project(":db"))
    implementation(project(":dialog:api"))
    implementation(project(":dialog:impl"))
    implementation(project(":memory:api"))
    implementation(project(":memory:impl"))
    implementation(libs.koog.agents)
    implementation(hnau.kotlinx.serialization.json)
}
