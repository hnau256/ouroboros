plugins {
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    api(project(":dto"))
    api(project(":task"))
}
