import javax.inject.Inject

plugins {
    id("familiar.android-app")
}

android {
    namespace = "com.vibeskoding.familiar.app"

    defaultConfig {
        applicationId = "com.vibeskoding.familiar"
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.0.0-m0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            // Code and resource shrinking, obfuscation and optimisation (R8, AGP 9.3+ DSL). The release artifact is
            // unsigned: CI builds it and the owner signs offline (DEC-21).
            optimization {
                enable = true
            }
        }
    }
}

// The licence texts and NOTICE.md ship inside the APK as assets under `licenses/` (Apache-2.0 section 4a, MIT notice).
abstract class CopyLicences @Inject constructor(private val files: FileSystemOperations) : DefaultTask() {
    @get:InputFile
    abstract val notice: RegularFileProperty

    @get:InputDirectory
    abstract val licenceTexts: DirectoryProperty

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @TaskAction
    fun copy() {
        files.sync {
            from(notice)
            from(licenceTexts)
            into(output.dir("licenses"))
        }
    }
}

val copyLicences = tasks.register<CopyLicences>("copyLicences") {
    notice.set(rootProject.layout.projectDirectory.file("NOTICE.md"))
    licenceTexts.set(rootProject.layout.projectDirectory.dir("legal/licenses"))
}

androidComponents {
    onVariants { variant -> variant.sources.assets?.addGeneratedSourceDirectory(copyLicences, CopyLicences::output) }
}

dependencies {
    implementation(projects.sharedCore)
    implementation(projects.sharedHost)
    implementation(projects.adapterClaudecode)
    implementation(projects.uiSystem)
    implementation(libs.androidx.activity.compose)
    // Installs the baseline profile (src/main/baseline-prof.txt) at first run on devices that need it.
    implementation(libs.androidx.profileinstaller)

    debugImplementation(libs.leakcanary.android)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.leakcanary.android.instrumentation)
}
