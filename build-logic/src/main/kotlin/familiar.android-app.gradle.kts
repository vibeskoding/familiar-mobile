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
