import java.nio.file.Files
import java.security.MessageDigest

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
        versionCode = 15
        versionName = "4.10"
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

// Linked worktrees have a .git file and use their own signing keys.
if (rootDir.resolve(".git").isDirectory && File.separatorChar == '\\') {
    val apk = layout.buildDirectory.file("outputs/apk/debug/app-debug.apk")
    val baseName = "惠千朔的游戏乐园-${android.defaultConfig.versionName}"
    tasks.matching { it.name == "assembleDebug" }.configureEach {
        doLast {
            val source = apk.get().asFile
            val folder = File("Y:/惠文通网盘")
            fun digest(file: File): String {
                val hash = MessageDigest.getInstance("SHA-256")
                file.inputStream().buffered().use { input ->
                    val buffer = ByteArray(65536)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        hash.update(buffer, 0, n)
                    }
                }
                return hash.digest().joinToString("") { "%02x".format(it) }
            }
            try {
                check(folder.isDirectory) { "Directory unavailable: $folder" }
                val sha = digest(source)
                var target = folder.resolve("$baseName.apk")
                if (target.exists() && digest(target) != sha) {
                    target = folder.resolve("$baseName-${sha.take(12)}.apk")
                }
                if (!target.exists()) {
                    val temp = Files.createTempFile(folder.toPath(), "$baseName-", ".part")
                    try {
                        source.inputStream().use { input ->
                            Files.newOutputStream(temp).use { output -> input.copyTo(output) }
                        }
                        check(digest(temp.toFile()) == sha) { "Incomplete copy" }
                        Files.move(temp, target.toPath())
                    } finally {
                        Files.deleteIfExists(temp)
                    }
                }
                check(digest(target) == sha) { "SHA-256 mismatch: $target" }
                logger.lifecycle("APK verified: $target SHA-256=$sha")
            } catch (e: Exception) {
                logger.warn("APK sync failed: ${e.message}. Local APK: $source")
            }
        }
    }
}
