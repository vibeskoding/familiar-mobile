pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android(\\..*)?")
                includeGroupByRegex("com\\.google(\\..*)?")
                includeGroupByRegex("androidx(\\..*)?")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android(\\..*)?")
                includeGroupByRegex("com\\.google(\\..*)?")
                includeGroupByRegex("androidx(\\..*)?")
            }
        }
        mavenCentral()
    }
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "familiar-mobile"

include(":shared-core")
include(":shared-host")
include(":adapter-claudecode")
include(":shared-fakes")
include(":ui-system")
include(":ui-render")
include(":feature-api")
include(":feature-computers")
include(":feature-approvals")
include(":feature-sessions")
include(":feature-chat")
include(":feature-composer")
include(":feature-terminal")
include(":feature-files")
include(":feature-settings")
include(":androidApp")
include(":architecture-test")
