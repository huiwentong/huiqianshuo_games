plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.local.games.gbabypuzzle"
    resourcePrefix = "babypuzzle_"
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
    // JUnit shipped with the pinned Gradle distribution, also available offline.
    val lib = gradle.gradleHomeDir!!.resolve("lib")
    testImplementation(files(lib.resolve("junit-4.13.2.jar"), lib.resolve("hamcrest-core-1.3.jar")))
    implementation(project(":core:game-api"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.foundation:foundation:1.7.8")
}

// Share the reviewed desktop artwork, attribution and music without shipping the HTML.
abstract class PuzzleAssets : DefaultTask() {
    @get:InputDirectory abstract val source: DirectoryProperty
    @get:OutputDirectory abstract val output: DirectoryProperty
    @get:Inject abstract val files: FileSystemOperations

    @TaskAction fun generate() {
        val pictures = source.dir("art").get().asFile.listFiles().orEmpty().filter { it.extension == "jpg" }
        require(pictures.size == 20)
        pictures.forEach { file ->
            val image = requireNotNull(javax.imageio.ImageIO.read(file)) { file.name }
            require(image.width - 2 * image.height in -2..2) { file.name }
            image.flush()
        }
        files.sync {
            from(source)
            include("art/*.jpg", "meadow.mp3")
            into(output.dir("babypuzzle"))
        }
        val catalog = source.file("books.js").get().asFile.readText()
        require(catalog.startsWith("const books = "))
        output.file("babypuzzle/books.json").get().asFile.writeText(catalog.removePrefix("const books = "))
    }
}

val puzzleAssets = tasks.register<PuzzleAssets>("generatePuzzleAssets") {
    source.set(layout.projectDirectory.dir("desktop"))
}

androidComponents.onVariants { variant ->
    variant.sources.assets?.addGeneratedSourceDirectory(puzzleAssets, PuzzleAssets::output)
}
