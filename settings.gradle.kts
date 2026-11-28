pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "LumoraAI"

include(":app")
include(":core")
include(":core-designsystem")
include(":core-ui")
include(":core-database")
include(":core-network")
include(":core-ai")
include(":core-editor")
include(":core-download")
include(":core-update")
include(":feature-home")
include(":feature-editor")
include(":feature-ai-editor")
include(":feature-magic-editor")
include(":feature-text-editor")
include(":feature-layers")
include(":feature-background")
include(":feature-filters")
include(":feature-stickers")
include(":feature-projects")
include(":feature-ai-assistant")
include(":feature-download-manager")
include(":feature-settings")
include(":feature-about")
