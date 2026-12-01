pluginManagement {
    repositories {
        google()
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
rootProject.name = "lockemon"
include(":core-gen3", ":app")

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.9.0"
}
