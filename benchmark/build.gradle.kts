plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.kotlin.android)
}

kotlin { jvmToolchain(17) }

android {
    namespace = "dev.lockemon.benchmark"
    compileSdk = 35
    targetProjectPath = ":app"
    defaultConfig {
        minSdk = 29
        targetSdk = 35
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes.create("benchmark") {
        isDebuggable = true
        signingConfig = signingConfigs.getByName("debug")
        matchingFallbacks += "benchmarkRelease"
    }
    experimentalProperties["android.experimental.self-instrumenting"] = true
}

androidComponents.beforeVariants { it.enable = it.buildType == "benchmark" }

dependencies {
    implementation(libs.macrobenchmark)
    implementation(libs.uiautomator)
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.runner)
}
