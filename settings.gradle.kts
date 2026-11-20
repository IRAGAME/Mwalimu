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
        // AAR llama.cpp vendorisé pour un build reproductible hors ligne.
        // Déclaré avant Maven Central pour que la résolution locale soit prioritaire.
        maven { url = uri(rootDir.resolve("ai/android/libs/repo")) }
        google()
        mavenCentral()
    }
}

rootProject.name = "MWALIMU"
include(":app")
include(":ai:engine")
include(":ai:android")
include(":orchestrator:api")
include(":orchestrator:core")
include(":orchestrator:runtime")
include(":orchestrator:testing")
include(":education:core")
include(":education:documents")
include(":education:android")
include(":education:cli")
include(":voice:api")
include(":voice:android")
