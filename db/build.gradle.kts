plugins {
    id(hnau.plugins.kotlin.serialization.get().pluginId)
    id(hnau.plugins.ksp.get().pluginId)
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    implementation(project(":dto"))
    implementation(project(":processor:api"))
    implementation(hnau.kotlinx.serialization.json)
    implementation(libs.sqlite.jdbc)
    implementation(libs.flyway.core)
}
