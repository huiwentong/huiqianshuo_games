plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.local.games.gsmartdraw"
    resourcePrefix = "smartdraw_"
    compileSdk = 35
    defaultConfig {
        minSdk = 26
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}

dependencies {
    // Use the JUnit bundled with the pinned Gradle distribution for offline builds.
    val lib = gradle.gradleHomeDir!!.resolve("lib")
    testImplementation(files(lib.resolve("junit-4.13.2.jar"), lib.resolve("hamcrest-core-1.3.jar")))
    implementation(project(":core:game-api"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.foundation:foundation:1.7.8")
}
