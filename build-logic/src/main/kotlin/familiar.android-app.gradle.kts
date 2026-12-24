import com.android.build.api.artifact.SingleArtifact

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

tasks.named("check") { dependsOn(checkShippedLibraries, checkPermissions) }
