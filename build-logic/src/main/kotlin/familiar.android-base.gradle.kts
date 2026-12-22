import com.android.build.api.dsl.CommonExtension

/**
 * Shared Android settings for `androidApp` and `ui-system`: API levels from the version catalog, Java 17 bytecode and a
 * lint run that treats every warning as an error (TE-119). Apply it after the Android plugin.
 */
plugins {
    id("familiar.quality")
}

val libs = the<VersionCatalogsExtension>().named("libs")

fun configureAndroid() {
    extensions.configure<CommonExtension> {
        compileSdk {
            version = release(libs.findVersion("compileSdk").get().requiredVersion.toInt()) {
                minorApiLevel = libs.findVersion("compileSdkMinor").get().requiredVersion.toInt()
            }
        }
        defaultConfig.minSdk = libs.findVersion("minSdk").get().requiredVersion.toInt()
        compileOptions.sourceCompatibility = JavaVersion.VERSION_17
        compileOptions.targetCompatibility = JavaVersion.VERSION_17
        lint.warningsAsErrors = true
        lint.abortOnError = true
        lint.checkDependencies = false
        lint.lintConfig = rootProject.layout.projectDirectory.file("config/lint/lint.xml").asFile
        // Gate self-test (tools/gates/verify-seeds.sh): compile gate-seeds/<name>/<module>/ as extra sources.
        providers.gradleProperty("seedViolation").orNull?.let { seed ->
            val seedDir = rootProject.layout.projectDirectory.dir("gate-seeds/$seed/${project.name}").asFile
            if (seedDir.isDirectory) sourceSets.getByName("main").kotlin.directories.add(seedDir.absolutePath)
        }
    }
}

pluginManager.withPlugin("com.android.application") { configureAndroid() }
pluginManager.withPlugin("com.android.library") { configureAndroid() }
