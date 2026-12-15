// settings.gradle.kts: tells Gradle WHERE to download things from and WHICH modules exist.
pluginManagement {
    repositories {
        google()            // Android plugins & libraries
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "sos-mesh"
include(":app") // our one and only module
