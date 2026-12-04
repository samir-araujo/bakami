dependencyResolutionManagement {
    @Suppress("UnstableApiUsage")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    versionCatalogs {
        create("libs") {
            from(files("../libs.versions.toml"))
        }
        create("bakamix") {
            from(files("../bakami.versions.toml"))
        }
    }
}

rootProject.name = "build-logic"
