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
        // The 220 MB Android runtime of Robolectric (tests only) and nothing else: Maven Central answers 429 for it.
        // Its checksum in gradle/verification-metadata.xml is the one Maven Central publishes, never one computed from
        // this download. See docs/decisions/dec-0004-robolectric-runtime-source.md.
        exclusiveContent {
            forRepository {
                maven("https://maven-central.storage-download.googleapis.com/maven2") {
                    name = "mavenCentralMirrorForRobolectricRuntime"
                }
            }
            filter { includeModule("org.robolectric", "android-all-instrumented") }
        }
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
