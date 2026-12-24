plugins {
    id("familiar.android-feature")
}

dependencies {
    implementation(projects.featureApi)
    // Stand-ins until every package is merged; then test code only (docs/build/parallel-plan.md, section 6).
    implementation(projects.sharedFakes)
    implementation(projects.adapterClaudecode)
    implementation(libs.termlib) {
        // Declared by the library, but none of its classes or resources uses them (checked in 0.4.0); it draws its
        // few controls with Compose Material 3. Look again with every new version.
        exclude(group = "com.google.android.material")
        exclude(group = "androidx.appcompat")
    }
}
