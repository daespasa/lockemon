buildscript {
    if (project.file("google-services.json").isFile) {
        repositories { google(); mavenCentral() }
        dependencies { classpath("com.google.gms:google-services:4.4.2") }
    }
}

plugins {
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.application)
    alias(libs.plugins.baselineprofile)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

if (file("google-services.json").isFile) apply(plugin = "com.google.gms.google-services")

kotlin { jvmToolchain(17) }

android {
    namespace = "dev.lockemon"
    compileSdk = 35

    val switchPreview = providers.gradleProperty("lockemonSwitchPreview").orNull == "true"
    val threeDsPreview = switchPreview || providers.gradleProperty("lockemon3dsPreview").orNull == "true"
    if (!threeDsPreview) packaging.jniLibs.excludes += "**/libcitra_libretro_android.so"
    if (switchPreview) {
        val libs = layout.buildDirectory.dir("switchLibs").get().asFile
        check(listOf("nro", "graphics").all { libs.resolve("arm64-v8a/liblockemon_${it}.so").isFile }) { "Run bash tools/switch/build.sh first" }
        sourceSets["main"].jniLibs.srcDir(libs)
    }
    defaultConfig {
        buildConfigField("boolean", "SWITCH_PREVIEW", switchPreview.toString())
        buildConfigField("boolean", "THREE_DS_PREVIEW", threeDsPreview.toString())
        manifestPlaceholders["threeDsEnabled"] = threeDsPreview
        manifestPlaceholders["switchEnabled"] = switchPreview
        applicationId = "dev.lockemon"
        ndk.abiFilters += listOf("arm64-v8a", "x86_64")
        minSdk = 26
        targetSdk = 35
        versionCode = 35
        versionName = "0.2.9-beta.17"
        if (switchPreview) {
            versionCode = 37
            versionName = "0.2.9-beta.17-switch"
        } else if (providers.gradleProperty("lockemon3dsPreview").orNull == "true") {
            versionCode = 36
            versionName = "0.2.9-beta.17-3ds"
        }
    }

    // Release key lives outside the repo; its LOCKEMON_* values come from ~/.gradle/gradle.properties.
    val storeFile = providers.gradleProperty("LOCKEMON_STORE_FILE").orNull
    if (storeFile != null) {
        signingConfigs.create("release") {
            this.storeFile = file(storeFile)
            storePassword = providers.gradleProperty("LOCKEMON_STORE_PASSWORD").get()
            keyAlias = providers.gradleProperty("LOCKEMON_KEY_ALIAS").get()
            keyPassword = providers.gradleProperty("LOCKEMON_KEY_PASSWORD").get()
        }
    }

    buildTypes.getByName("release") {
        signingConfigs.findByName("release")?.let { signingConfig = it }
        isMinifyEnabled = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }

    testOptions.unitTests.isIncludeAndroidResources = true

    buildFeatures { compose = true; buildConfig = true }
}

// Both measurement targets exercise the same offline room. Production stays on the server-backed flow.
androidComponents.finalizeDsl { extension ->
    extension.buildTypes.findByName("benchmarkRelease")?.applicationIdSuffix = ".perf"
    extension.buildTypes.findByName("nonMinifiedRelease")?.applicationIdSuffix = ".profile"
    listOf("nonMinifiedRelease", "benchmarkRelease").forEach { variant ->
        extension.sourceSets.maybeCreate(variant).apply {
            java.srcDir("src/benchmark/java")
            manifest.srcFile("src/benchmark/AndroidManifest.xml")
        }
    }
}

baselineProfile {
    automaticGenerationDuringBuild = false
    filter { exclude("dev.lockemon.benchmark.**") }
}

dependencies {
    implementation(libs.profileinstaller)
    implementation(libs.core.splashscreen)
    baselineProfile(project(":baselineprofile"))
    implementation(libs.libretrodroid)
    implementation(libs.zxing.core)
    implementation(libs.code.scanner)
    implementation(libs.firebase.messaging)
    implementation(libs.work.runtime)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.security.crypto)
    implementation(libs.datastore.preferences)
    ksp(libs.room.compiler)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.kotlin.test)
    implementation(project(":core-gen3"))
    implementation(project(":core-nds"))
    implementation(project(":randomizer-zx"))
    implementation(platform(libs.compose.bom))
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.activity)
}
