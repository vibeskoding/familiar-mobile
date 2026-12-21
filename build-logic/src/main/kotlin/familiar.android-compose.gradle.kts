import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradlePluginExtension

/**
 * Compose for an Android module: the Compose compiler plugin (same version as Kotlin), the BOM and the stability
 * configuration. The compiler reports that the stability gate reads are set up in `familiar.compose-stability`.
 */
plugins {
    id("org.jetbrains.kotlin.plugin.compose")
    id("familiar.android-base")
    id("familiar.compose-stability")
}

val libs = the<VersionCatalogsExtension>().named("libs")

extensions.configure<ComposeCompilerGradlePluginExtension> {
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("config/compose/stability.conf"))
}

dependencies {
    "implementation"(platform(libs.findLibrary("compose-bom").get()))
    "implementation"(libs.findLibrary("compose-ui").get())
    "implementation"(libs.findLibrary("compose-foundation").get())
}
