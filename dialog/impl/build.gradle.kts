plugins {
    id(hnau.plugins.kotlin.serialization.get().pluginId)
    id(hnau.plugins.ksp.get().pluginId)
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    implementation(project(":dialog:api"))
    implementation(project(":llm:impl"))
    implementation(project(":dto"))
    implementation(project(":memory:api"))
    implementation(libs.koog.agents)
    implementation(libs.koog.deepseek.client)
    implementation(hnau.kotlinx.serialization.json)

    testImplementation(kotlin("test-junit5"))
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}
