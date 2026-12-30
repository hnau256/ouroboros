plugins {
    id(hnau.plugins.kotlin.serialization.get().pluginId)
    id(hnau.plugins.ksp.get().pluginId)
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    implementation(project(":dialog:api"))
    implementation(project(":dto"))
    implementation(project(":db"))
    implementation(hnau.kotlinx.serialization.json)

    testImplementation(project(":koog"))
}
