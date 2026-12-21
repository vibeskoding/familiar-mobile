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
