plugins {
    id("familiar.android-feature")
}

dependencies {
    implementation(projects.adapterClaudecode)
    implementation(projects.featureApi)
    // Stand-ins until every package is merged; then test code only (docs/build/parallel-plan.md, section 6).
    implementation(projects.sharedFakes)
    implementation(projects.uiRender)
}

// The Android runtime of the tests closes shared memory through a class that Java 21 hides.
tasks.withType<Test>().configureEach {
    jvmArgs("--add-exports=java.base/jdk.internal.access=ALL-UNNAMED")
}
