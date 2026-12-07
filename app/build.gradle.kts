plugins {
    id(hnau.plugins.ksp.get().pluginId)
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    implementation(hnau.ktor.server.core)
    implementation(hnau.ktor.server.cio)

    implementation(project(":dto"))
    implementation(project(":db"))
    implementation(project(":i18n"))
    implementation(project(":llm:impl"))
    implementation(project(":llm:api"))
    implementation(project(":dialog:api"))
    implementation(project(":dialog:impl"))
    implementation(project(":ui:common"))
    implementation(project(":ui:server"))
}

dependencies {
    testImplementation(kotlin("test-junit5"))
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation(hnau.ktor.client.cio)
    testImplementation(libs.remotestate.client)
    testImplementation(libs.bcrypt)
}

tasks.test {
    useJUnitPlatform()
}
