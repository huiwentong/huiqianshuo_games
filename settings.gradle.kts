pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com[.]android.*")
                includeGroupByRegex("androidx[.].*")
                includeGroupByRegex("com[.]google[.](android|testing).*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com[.]android.*")
                includeGroupByRegex("androidx[.].*")
                includeGroupByRegex("com[.]google[.](android|testing).*")
            }
        }
        mavenCentral()
    }
}
rootProject.name = "AndroidDev"
include(":app", ":core:game-api")
include(":games:balloon")
include(":games:match3")
include(":games:brick")
include(":games:skyfighter")
include(":games:smartdraw")
// Library only until gameplay is ready.
include(":games:babypuzzle")
// game-module-anchor
