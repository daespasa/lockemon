pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        exclusiveContent {
            forRepository { maven("https://jitpack.io") }
            filter { includeModule("com.github.Swordfish90", "LibretroDroid") }
        }
        google()
        mavenCentral()
    }
}
rootProject.name = "lockemon"
include(":randomizer-zx", ":core-gen3", ":core-nds", ":app", ":baselineprofile", ":benchmark")

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.9.0"
}
