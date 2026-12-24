import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.FilterConfiguration
import java.util.Properties

/**
 * Convention for the Android application module: AGP application plugin, Compose, shared Android settings, and the
 * licence texts and NOTICE.md shipped inside the APK as assets under `licenses/` (Apache-2.0 section 4a, MIT notice).
 */
plugins {
    id("com.android.application")
    id("familiar.android-compose")
}

val copyLicences = tasks.register<CopyLicences>("copyLicences") {
    notice.set(rootProject.layout.projectDirectory.file("NOTICE.md"))
    licenceTexts.set(rootProject.layout.projectDirectory.dir("legal/licenses"))
}

androidComponents {
    onVariants { variant -> variant.sources.assets?.addGeneratedSourceDirectory(copyLicences, CopyLicences::output) }
}

/** A reviewed list of the repository; a gate self-test (tools/gates/verify-seeds.sh) may bring its own. */
fun reviewedList(path: String, seeded: String): RegularFile {
    val root = rootProject.layout.projectDirectory
    return providers.gradleProperty("seedViolation").orNull
        ?.let { root.file("gate-seeds/$it/$seeded") }
        ?.takeIf { it.asFile.isFile }
        ?: root.file(path)
}

val checkShippedLibraries = tasks.register<CheckShippedLibraries>("checkShippedLibraries") {
    group = "verification"
    description = "Fails on a shipped library without a reviewed, allowed licence (TE-74)."
    register.set(reviewedList("legal/shipped-libraries.tsv", "legal/shipped-libraries.tsv"))
}

val checkPermissions = tasks.register<CheckPermissions>("checkPermissions") {
    group = "verification"
    description = "Fails on a permission in the release manifest that is not on the reviewed list (TE-74)."
    allowed.set(reviewedList("config/permissions/allowed.txt", "permissions/allowed.txt"))
}

androidComponents {
    onVariants(selector().withName("release")) { variant ->
        val root = variant.runtimeConfiguration.incoming.resolutionResult.rootComponent
        checkShippedLibraries.configure { libraries.set(root.map(::externalLibraries)) }
        checkPermissions.configure { mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)) }
    }
}

/** Every processor type that Android 13 and later runs on; no phone is left out (owner, 2026-12-25). */
val processorTypes = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")

/** The number of this build from gradle/version.properties, which a person raises for each test build. */
val buildNumber = providers.fileContents(rootProject.layout.projectDirectory.file("gradle/version.properties"))
    .asText
    .map { text -> Properties().apply { load(text.reader()) }.getProperty("build").toInt() }

/** The commit of the sources, so that a build can be told from another with the same number; "" outside of git. */
val commit = providers.exec {
    commandLine("git", "rev-parse", "--short", "HEAD")
    workingDir = rootProject.projectDir
    isIgnoreExitValue = true
}.standardOutput.asText.map { it.trim() }

android {
    defaultConfig {
        versionCode = buildNumber.get()
        versionName = "0.0.${buildNumber.get()}" + commit.get().let { if (it.isEmpty()) "" else "+$it" }
    }
    splits {
        abi {
            isEnable = true
            reset()
            include(*processorTypes.toTypedArray())
            isUniversalApk = true
        }
    }
}

// The native libraries of four processor types do not fit into one download (NFR-R7), so a release has one APK for each.
// A debug build is the one universal APK, which installs on every phone and emulator by hand.
androidComponents {
    onVariants { variant ->
        val isRelease = variant.buildType == "release"
        variant.outputs.forEach { output ->
            val isForOneType = output.filters.any { it.filterType == FilterConfiguration.FilterType.ABI }
            output.enabled.set(isForOneType == isRelease)
        }
    }
}

/** 15 MB, the hard limit of NFR-R7 for the APK of one processor type. */
val maxApkBytes = 15_000_000L

val checkReleaseApks = tasks.register<CheckReleaseApks>("checkReleaseApks") {
    group = "verification"
    description = "Fails on a release APK that is too large or holds an unlisted or unaligned native library (TE-74)."
    allowed.set(reviewedList("config/native/allowed.txt", "native/allowed.txt"))
    processors.set(processorTypes)
    maxBytes.set(maxApkBytes)
    report.set(layout.buildDirectory.file("reports/apk-size.tsv"))
}

androidComponents {
    onVariants(selector().withName("release")) { variant ->
        checkReleaseApks.configure { apks.set(variant.artifacts.get(SingleArtifact.APK)) }
    }
}

tasks.named("check") { dependsOn(checkShippedLibraries, checkPermissions) }
