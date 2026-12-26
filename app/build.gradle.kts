plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.local.balloons"
    compileSdk = 35
    defaultConfig {
        minSdk = 26
        targetSdk = 35
        applicationId = "dev.local.balloons"
        versionCode = 7
        versionName = "4.2"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}

dependencies {
    implementation(project(":core:game-api"))
    implementation(project(":games:balloon"))
    implementation(project(":games:match3"))
    implementation(project(":games:brick"))
    implementation(project(":games:skyfighter"))
    implementation(project(":games:smartdraw"))
    implementation(project(":games:babypuzzle"))
    implementation(project(":games:tank"))
    // game-dependency-anchor
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.foundation:foundation:1.7.8")
}
