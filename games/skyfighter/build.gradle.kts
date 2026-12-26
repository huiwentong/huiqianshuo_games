plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.local.games.gskyfighter"
    resourcePrefix = "skyfighter_"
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
    // Reuse JUnit bundled with the pinned Gradle wrapper for offline builds.
    val junit = fileTree("${gradle.gradleHomeDir}/lib") {
        include("**/junit-4.13.2.jar", "**/hamcrest-core-1.3.jar")
    }
    if (junit.files.size == 2) testImplementation(junit) else testImplementation("junit:junit:4.13.2")
    implementation(project(":core:game-api"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.foundation:foundation:1.7.8")
}
